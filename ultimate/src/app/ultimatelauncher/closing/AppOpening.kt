package app.ultimatelauncher.closing

import android.app.ActivityOptions
import android.view.View
import androidx.annotation.AnimRes
import androidx.annotation.StringRes
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.AnimationSpeed
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlin.math.abs

/**
 * What an app looks like while it opens.
 *
 * @property files one for each of [AnimationSpeed.DURATIONS]. Android plays them outside of the launcher, so their time
 * can't change.
 */
enum class OpeningEffect(@param:StringRes val label: Int, private val files: List<Int>) {
    /** Android's own one. It's the only one that starts at the icon, and always has the same speed. */
    ICON(R.string.app_opening_icon, emptyList()),
    ZOOM(R.string.app_opening_zoom, listOf(R.anim.app_opening_zoom_very_fast, R.anim.app_opening_zoom_fast, R.anim.app_opening_zoom_normal, R.anim.app_opening_zoom_slow, R.anim.app_opening_zoom_very_slow)),
    SLIDE_UP(R.string.app_opening_slide_up, listOf(R.anim.app_opening_up_very_fast, R.anim.app_opening_up_fast, R.anim.app_opening_up_normal, R.anim.app_opening_up_slow, R.anim.app_opening_up_very_slow)),
    SLIDE_IN(R.string.app_opening_slide_in, listOf(R.anim.app_opening_side_very_fast, R.anim.app_opening_side_fast, R.anim.app_opening_side_normal, R.anim.app_opening_side_slow, R.anim.app_opening_side_very_slow)),
    FADE(R.string.app_opening_fade, listOf(R.anim.app_opening_fade_very_fast, R.anim.app_opening_fade_fast, R.anim.app_opening_fade_normal, R.anim.app_opening_fade_slow, R.anim.app_opening_fade_very_slow)),
    NONE(R.string.app_opening_none, emptyList()),
    ;

    @AnimRes
    fun getFile(duration: Float) = files.at(duration)
}

private val STAY = listOf(R.anim.app_opening_stay_very_fast, R.anim.app_opening_stay_fast, R.anim.app_opening_stay_normal, R.anim.app_opening_stay_slow, R.anim.app_opening_stay_very_slow)

private fun List<Int>.at(duration: Float) = AnimationSpeed.DURATIONS.zip(this).minByOrNull { (speed, _) -> abs(speed - duration) }?.second ?: 0

object AppOpening {
    /** Since Android 14, only apps of the phone itself can change how another app opens. */
    val canChange = !Utilities.ATLEAST_U

    /** Null if the app grows out of the icon. */
    @JvmStatic
    fun createOptions(icon: View): ActivityOptions? {
        val context = icon.context
        if (LessMotion.isOn(context)) return ActivityOptions.makeCustomAnimation(context, android.R.anim.fade_in, android.R.anim.fade_out)
        if (!canChange) return null
        val s = UltimateSettings.get(context)
        val duration = s.animationDuration.value
        return when (val effect = s.openingEffect.value) {
            OpeningEffect.ICON -> null
            OpeningEffect.NONE -> ActivityOptions.makeCustomAnimation(context, 0, 0)
            else -> ActivityOptions.makeCustomAnimation(context, effect.getFile(duration), STAY.at(duration))
        }
    }
}
