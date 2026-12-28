package app.ultimatelauncher.video

import android.app.WallpaperColors
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaPlayer
import android.os.Build
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Utilities
import java.io.IOException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Plays the video behind the home screen. It stands still as soon as something covers it. */
class VideoWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = VideoEngine()

    private inner class VideoEngine : Engine() {
        private val scope = MainScope()
        private val power = getSystemService(PowerManager::class.java)
        private var player: MediaPlayer? = null
        private var isPrepared = false
        private var playMode = VideoPlayMode.LOOP
        private var savesPower = true

        private val powerReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = update()
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            registerReceiver(powerReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
            val prefs = UltimateSettings.get(this@VideoWallpaperService)
            combine(prefs.videoPlayMode.flow, prefs.videoSavesPower.flow) { mode, saves ->
                playMode = mode
                savesPower = saves
                player?.isLooping = mode == VideoPlayMode.LOOP
                update()
            }.launchIn(scope)
            VideoWallpaper.changes.drop(1).onEach {
                if (surfaceHolder.surface.isValid) open(surfaceHolder)
                if (Utilities.ATLEAST_O_MR1) notifyColorsChanged()
            }.launchIn(scope)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            open(holder)
        }

        private fun open(holder: SurfaceHolder) {
            release()
            val video = VideoWallpaper.getFile(this@VideoWallpaperService)
            if (!video.exists()) return
            val newPlayer = MediaPlayer()
            player = newPlayer
            newPlayer.setOnPreparedListener {
                isPrepared = true
                it.isLooping = playMode == VideoPlayMode.LOOP
                it.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                // Shows the first picture, also if the video may not play now
                it.seekTo(0)
                update()
            }
            newPlayer.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "The video stopped: $what, $extra")
                release()
                true
            }
            try {
                newPlayer.setDataSource(video.path)
                newPlayer.setSurface(holder.surface)
                newPlayer.setVolume(0f, 0f)
                newPlayer.prepareAsync()
            } catch (e: IOException) {
                Log.w(TAG, "Can't open the video", e)
                release()
            } catch (e: IllegalArgumentException) {
                // The surface is gone already
                Log.w(TAG, "Can't show the video", e)
                release()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            val player = player
            if (visible && player != null && isPrepared && playMode == VideoPlayMode.ONCE && !player.isPlaying) player.seekTo(0)
            update()
        }

        private fun update() {
            val player = player ?: return
            if (!isPrepared) return
            val shouldPlay = isVisible && !(savesPower && power.isPowerSaveMode)
            when {
                shouldPlay && !player.isPlaying -> player.start()
                !shouldPlay && player.isPlaying -> player.pause()
            }
        }

        private fun release() {
            isPrepared = false
            player?.release()
            player = null
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onComputeColors(): WallpaperColors? = VideoWallpaper.loadFrame(this@VideoWallpaperService)?.let(WallpaperColors::fromBitmap)

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            release()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            scope.cancel()
            unregisterReceiver(powerReceiver)
            release()
            super.onDestroy()
        }
    }

    private companion object {
        const val TAG = "VideoWallpaper"
    }
}
