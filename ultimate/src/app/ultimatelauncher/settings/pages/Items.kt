package app.ultimatelauncher.settings.pages

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.Flags
import com.android.launcher3.R

internal fun GroupBuilder.gesture(setting: Setting<Action>, @StringRes title: Int, @StringRes summary: Int, isVisible: Condition? = null) = custom(title, summary, isVisible) {
    val value = setting.asState().value
    GestureRow(text(title), value, summary = text(summary), onChoose = setting::set)
}

internal fun GroupBuilder.shape(to: Route, setting: Setting<IconShape>, @StringRes title: Int, @StringRes summary: Int) = link(
    to,
    title,
    summary,
    end = { ShapePicture(setting.asState().value, MaterialTheme.colorScheme.primary, size = 40.dp) },
) { text(setting.asState().value.label) }

/** Cheap ones only buzz, which isn't nice while scrolling. */
internal fun hasGoodVibrator(context: Context): Boolean {
    val vibrator = context.getSystemService(Vibrator::class.java)
    if (vibrator?.hasVibrator() != true) return false
    if (!Flags.msdlFeedback() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
    return vibrator.arePrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)[0] ||
        vibrator.areEffectsSupported(VibrationEffect.EFFECT_CLICK)[0] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
}
