package app.ultimatelauncher.gestures

import androidx.annotation.StringRes
import app.ultimatelauncher.Edition
import com.android.launcher3.R

/** What three, four or five fingers can do on the home screen. */
enum class MultiFingerMove(@param:StringRes val label: Int) {
    SWIPE_UP(R.string.multi_finger_swipe_up),
    SWIPE_DOWN(R.string.multi_finger_swipe_down),
    SWIPE_LEFT(R.string.multi_finger_swipe_left),
    SWIPE_RIGHT(R.string.multi_finger_swipe_right),
    TAP(R.string.multi_finger_tap),
    DOUBLE_TAP(R.string.multi_finger_double_tap),
    PINCH_IN(R.string.gesture_pinch_in),
    PINCH_OUT(R.string.gesture_pinch_out),
    ;

    /** The name under which the action of this gesture is stored, such as "3_SWIPE_UP". */
    fun key(fingers: Int) = "${fingers}_$name"
}

object MultiFingerGestures {
    val FINGERS = 3..5

    val DEFAULT_ACTIONS: Map<String, Action> = mapOf(
        MultiFingerMove.SWIPE_DOWN.key(3) to if (Edition.isPlay) SimpleAction.NOTHING else SimpleAction.SCREENSHOT,
        MultiFingerMove.SWIPE_UP.key(3) to SimpleAction.VOLUME,
        MultiFingerMove.TAP.key(3) to SimpleAction.PLAY_PAUSE,
        MultiFingerMove.PINCH_IN.key(4) to SimpleAction.PAGE_MANAGER,
    )
}

/** How far the fingers have to move. */
enum class GestureSensitivity(@param:StringRes val label: Int, val distance: Float) {
    LOW(R.string.gesture_sensitivity_low, 1.6f),
    NORMAL(R.string.gesture_sensitivity_normal, 1f),
    HIGH(R.string.gesture_sensitivity_high, 0.6f),
}
