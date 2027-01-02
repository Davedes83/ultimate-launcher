package app.ultimatelauncher.util

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.ui.Option
import com.android.launcher3.R

/**
 * Makes the launcher's own animations faster or slower. This comes on top of the animation speed
 * that is set for the whole phone in the developer options.
 */
object AnimationSpeed {

    const val DEFAULT_DURATION = 1f
    private const val TAG = "AnimationSpeed"

    /** All of them, see [options]. */
    val DURATIONS = listOf(0.5f, 0.75f, DEFAULT_DURATION, 1.5f, 2f)

    private var isChanged = false

    /** @param duration how long animations take compared to normal, so lower is faster. */
    fun apply(context: Context, duration: Float) {
        if (duration == DEFAULT_DURATION && !isChanged) return
        val systemDuration = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        try {
            ValueAnimator.setDurationScale(systemDuration * duration)
            isChanged = duration != DEFAULT_DURATION
        } catch (t: Throwable) {
            // This isn't a public method, so a phone maker could have removed it.
            Log.w(TAG, "Failed to change the animation speed", t)
        }
    }

    val options: List<Option<Float>> get() = listOf(
        R.string.animation_speed_very_fast,
        R.string.animation_speed_fast,
        R.string.animation_speed_normal,
        R.string.animation_speed_slow,
        R.string.animation_speed_very_slow,
    ).zip(DURATIONS) { label, duration -> entry(duration, label) }

    private fun entry(duration: Float, labelResId: Int) = Option(duration) { stringResource(labelResId) }
}
