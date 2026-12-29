package app.ultimatelauncher.settings.pages

import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import app.ultimatelauncher.gestures.GestureSensitivity
import app.ultimatelauncher.gestures.MultiFingerMove
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.gestures.Sleep
import app.ultimatelauncher.gestures.SleepMode
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.util.DisplayController
import com.android.launcher3.util.NavigationMode

internal fun gesturesPage(s: UltimateSettings) = page(R.string.gestures_label) {
    group(R.string.gestures_one_finger) {
        gesture(s.bottomEdgeAction, R.string.gesture_bottom_edge_swipe, R.string.gesture_bottom_edge_swipe_description)
        gesture(s.swipeUpAction, R.string.gesture_swipe_up, R.string.gesture_swipe_up_description)
        gesture(s.swipeDownAction, R.string.gesture_swipe_down, R.string.gesture_swipe_down_description)
        gesture(s.doubleTapAction, R.string.gesture_double_tap, R.string.gesture_double_tap_description)
    }
    group(R.string.gestures_two_fingers) {
        gesture(s.twoFingerSwipeUpAction, R.string.gesture_two_finger_swipe_up, R.string.gesture_two_finger_swipe_up_description)
        gesture(s.twoFingerSwipeDownAction, R.string.gesture_two_finger_swipe_down, R.string.gesture_two_finger_swipe_down_description)
        gesture(s.pinchInAction, R.string.gesture_pinch_in, R.string.gesture_pinch_in_description)
        gesture(s.pinchOutAction, R.string.gesture_pinch_out, R.string.gesture_pinch_out_description)
    }
    group(R.string.gestures_more_fingers) {
        link(Route.MultiFinger, R.string.multi_finger_label, R.string.multi_finger_short_description) { text(if (s.multiFingerGestures.asState().value) R.string.multi_finger_on else R.string.multi_finger_off) }
    }
    group(R.string.gestures_buttons) {
        gesture(s.homeAction, R.string.gesture_home_tap, R.string.gesture_home_tap_description) {
            // Otherwise it's the swipe from the bottom edge
            DisplayController.getNavigationMode(LocalContext.current) != NavigationMode.NO_BUTTON
        }
        gesture(s.backAction, R.string.gesture_back_tap, R.string.gesture_back_tap_description)
    }
    group(R.string.gestures_touch) {
        choice(s.swipeSensitivity, R.string.swipe_sensitivity, GestureSensitivity.entries.map { Option(it) { text(it.label) } }, R.string.swipe_sensitivity_description)
        choice(s.sleepMode, R.string.sleep_mode_label, Sleep.modes.map { Option(it) { text(it.label) } }, R.string.sleep_mode_description)
    }
}

/** What gestures with three, four and five fingers do. */
internal fun multiFingerPage(s: UltimateSettings) = page(R.string.multi_finger_label) {
    mainSwitch(s.multiFingerGestures, R.string.multi_finger_switch, R.string.multi_finger_description)
    listOf(3 to R.string.multi_finger_3, 4 to R.string.multi_finger_4, 5 to R.string.multi_finger_5).forEach { (fingers, title) ->
        group(title) {
            MultiFingerMove.entries.forEach { move ->
                // Without a title, because a search would find the same one three times
                custom {
                    val actions by s.multiFingerActions.asState()
                    val key = move.key(fingers)
                    GestureRow(text(move.label), actions[key] ?: SimpleAction.NOTHING) { s.multiFingerActions.set(actions + (key to it)) }
                }
            }
        }
    }
    group(R.string.multi_finger_touch) {
        choice(s.multiFingerSensitivity, R.string.gesture_sensitivity, GestureSensitivity.entries.map { Option(it) { text(it.label) } }, R.string.swipe_sensitivity_description)
        switch(s.multiFingerVibration, R.string.gesture_vibration, R.string.gesture_vibration_description)
    }
}
