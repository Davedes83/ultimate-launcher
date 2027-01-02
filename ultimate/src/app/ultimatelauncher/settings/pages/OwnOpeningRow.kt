package app.ultimatelauncher.settings.pages

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.closing.OwnOpening
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** What the phone says now. The user can only change it in Android's settings. */
private data class PhoneAnimations(val areOff: Boolean, val canPlayOurs: Boolean, val hasDeveloperOptions: Boolean) {
    companion object {
        fun of(context: Context) = PhoneAnimations(
            areOff = OwnOpening.isAndroidsOff(context),
            canPlayOurs = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f && ValueAnimator.areAnimatorsEnabled(),
            hasDeveloperOptions = Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1,
        )
    }
}

/** Turns on the launcher's own animation, and shows what the user has to change in Android's settings for it. */
@Composable
internal fun OwnOpeningRow(s: UltimateSettings) {
    val context = LocalContext.current
    val isOn = s.ownOpening.asState().value
    var phone by remember { mutableStateOf(PhoneAnimations.of(context)) }
    // Only then it's likely that the user wants Android's animations back
    var wasTurnedOff by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        phone = PhoneAnimations.of(context)
        onPauseOrDispose { }
    }
    Column {
        SwitchRow(
            title = text(R.string.app_opening_own),
            isOn = isOn,
            onChange = {
                s.ownOpening.set(it)
                wasTurnedOff = !it
            },
            summary = text(R.string.app_opening_own_description),
        )
        val openScales = { context.openPhoneSetting(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "transition_animation_scale") }
        when {
            isOn && !phone.areOff && !phone.hasDeveloperOptions ->
                NoticeRow(text(R.string.app_opening_own_hidden_title), text(R.string.app_opening_own_hidden), text(R.string.app_opening_own_about)) { context.openPhoneSetting(Settings.ACTION_DEVICE_INFO_SETTINGS, "build_number") }
            isOn && !phone.areOff -> NoticeRow(text(R.string.app_opening_own_step_title), text(R.string.app_opening_own_step), text(R.string.app_opening_own_open), openScales)
            isOn && !phone.canPlayOurs -> NoticeRow(text(R.string.app_opening_own_step_title), text(R.string.app_opening_own_animator), text(R.string.app_opening_own_open), openScales)
            !isOn && wasTurnedOff && phone.areOff -> NoticeRow(text(R.string.app_opening_own_back_title), text(R.string.app_opening_own_back), text(R.string.app_opening_own_open), openScales)
        }
    }
}
