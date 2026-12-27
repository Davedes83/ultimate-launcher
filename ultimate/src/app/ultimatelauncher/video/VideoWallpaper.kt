package app.ultimatelauncher.video

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.graphics.scale
import com.android.launcher3.R
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** When the video moves. */
enum class VideoPlayMode(@param:StringRes val label: Int) {
    LOOP(R.string.video_wallpaper_loop),
    ONCE(R.string.video_wallpaper_once),
}

/** The video that the user chose as wallpaper. The launcher keeps its own copy of it. */
object VideoWallpaper {
    private const val TAG = "VideoWallpaper"
    private const val FRAME_SIZE = 720

    private val changeCount = MutableStateFlow(0)

    /** Changes when there is another video. */
    val changes = changeCount.asStateFlow()

    enum class SaveResult { SAVED, NOT_PLAYABLE, NO_SPACE }

    fun getFile(context: Context) = File(context.filesDir, "video_wallpaper")

    private fun getFrameFile(context: Context) = File(context.filesDir, "video_wallpaper_frame")

    fun exists(context: Context) = getFile(context).exists()

    /** Copies the video. Takes a while for a long one, so don't call this on the main thread. */
    fun save(context: Context, source: Uri): SaveResult = try {
        val size = context.contentResolver.openAssetFileDescriptor(source, "r")?.use { it.length } ?: 0
        if (size > context.filesDir.usableSpace * 0.8) {
            SaveResult.NO_SPACE
        } else {
            context.contentResolver.openInputStream(source)?.use { save(context, it) } ?: SaveResult.NOT_PLAYABLE
        }
    } catch (e: IOException) {
        Log.w(TAG, "Can't read the video", e)
        SaveResult.NOT_PLAYABLE
    } catch (e: SecurityException) {
        Log.w(TAG, "Can't read the video", e)
        SaveResult.NOT_PLAYABLE
    }

    /** The one that was there before stays if this one can't be used. */
    fun save(context: Context, input: InputStream): SaveResult {
        val copy = File(context.filesDir, "video_wallpaper_new")
        try {
            copy.outputStream().use(input::copyTo)
            val frame = readFrame(copy) ?: return SaveResult.NOT_PLAYABLE
            getFrameFile(context).outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (!copy.renameTo(getFile(context))) return SaveResult.NO_SPACE
        } catch (e: IOException) {
            Log.w(TAG, "Can't copy the video", e)
            return SaveResult.NO_SPACE
        } finally {
            copy.delete()
        }
        // Until now, Android doesn't offer this wallpaper to anyone
        context.packageManager.setComponentEnabledSetting(
            getComponent(context),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        changeCount.value++
        return SaveResult.SAVED
    }

    private fun readFrame(video: File): Bitmap? {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(video.path)
            val frame = reader.getFrameAtTime(0) ?: return null
            val scale = FRAME_SIZE / minOf(frame.width, frame.height).toFloat()
            if (scale < 1) frame.scale((frame.width * scale).toInt(), (frame.height * scale).toInt()) else frame
        } catch (e: RuntimeException) {
            // Thrown for everything that isn't a video
            Log.w(TAG, "Can't play the video", e)
            null
        } finally {
            reader.release()
        }
    }

    /** The first picture of the video. */
    fun loadFrame(context: Context): Bitmap? = BitmapFactory.decodeFile(getFrameFile(context).path)

    fun copyFrame(context: Context, target: File) {
        val frame = getFrameFile(context)
        if (frame.exists()) frame.copyTo(target, overwrite = true)
    }

    fun isInUse(context: Context) = WallpaperManager.getInstance(context).wallpaperInfo?.component == getComponent(context)

    private fun getComponent(context: Context) = ComponentName(context, VideoWallpaperService::class.java)

    /** Android shows the wallpaper first, and asks if it's for the home screen or the lock screen too. */
    fun createSetIntent(context: Context): Intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, getComponent(context))
}
