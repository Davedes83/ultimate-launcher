package app.ultimatelauncher.gestures

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import android.widget.Toast
import com.android.launcher3.R

/** Volume and music. */
object SoundActions {
    fun showVolume(context: Context) = context.audio.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)

    /** Switches between ringing and vibrating. */
    fun toggleVibrate(context: Context) {
        val audio = context.audio
        val vibrates = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL
        val text = try {
            audio.ringerMode = if (vibrates) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
            if (vibrates) R.string.action_vibrate_on else R.string.action_vibrate_off
        } catch (_: SecurityException) {
            // "Do not disturb" is on
            R.string.action_vibrate_blocked
        }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun playOrPause(context: Context) = context.pressKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun playNext(context: Context) = context.pressKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    fun playPrevious(context: Context) = context.pressKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    private fun Context.pressKey(key: Int) = listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { audio.dispatchMediaKeyEvent(KeyEvent(it, key)) }

    private val Context.audio get() = getSystemService(AudioManager::class.java)
}
