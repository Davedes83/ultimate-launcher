package app.ultimatelauncher.gestures

import androidx.annotation.StringRes
import com.android.launcher3.R

/** Where an icon can be swiped to. The actions are saved with these names. */
enum class Direction(@param:StringRes val label: Int) {
    SWIPE_UP(R.string.gesture_swipe_up),
    SWIPE_DOWN(R.string.gesture_swipe_down),
    SWIPE_LEFT(R.string.gesture_swipe_left),
    SWIPE_RIGHT(R.string.gesture_swipe_right),
    ;

    val isVertical get() = this == SWIPE_UP || this == SWIPE_DOWN
}
