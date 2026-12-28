package app.ultimatelauncher.grid

import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import com.android.launcher3.BubbleTextView
import com.android.launcher3.DeviceProfile

/** Where the name of an icon on the home screen is. A phone that is held sideways has more room beside the icons. */
enum class NamePlace {
    BELOW,
    BESIDE,
    HIDDEN,
    ;

    companion object {
        /** Between the icon and its name, compared to the size of the icon. */
        private const val GAP = 0.16f

        /** Big icons fill their cells, and the dock is only as wide as its icons. */
        @JvmStatic
        fun find(profile: DeviceProfile, isOnPage: Boolean, isBig: Boolean) = when {
            !profile.namesBesideIcons -> BELOW
            isOnPage && !isBig -> BESIDE
            else -> HIDDEN
        }

        private fun getGap(profile: DeviceProfile) = (profile.iconSizePx * GAP).toInt()

        /** Moves the [name] of a folder or an app pair, which has its picture in another view. */
        @JvmStatic
        fun move(name: BubbleTextView, place: NamePlace, profile: DeviceProfile, topMargin: Int) {
            val isBeside = place == BESIDE
            name.layoutParams = (name.layoutParams as FrameLayout.LayoutParams).also {
                it.gravity = if (isBeside) Gravity.TOP or Gravity.START else Gravity.TOP or Gravity.CENTER_HORIZONTAL
                it.marginStart = if (isBeside) profile.iconSizePx + getGap(profile) else 0
                it.topMargin = if (isBeside) 0 else topMargin
                it.height = if (isBeside) profile.iconSizePx else MATCH_PARENT
            }
            name.namePlace = place
        }

        /** Applies the place to the text of a [view], whose icon is moved by itself. */
        @JvmStatic
        fun align(view: BubbleTextView, place: NamePlace, profile: DeviceProfile) = with(view) {
            val isBeside = place == BESIDE
            gravity = if (isBeside) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER_HORIZONTAL
            // Otherwise the language of the name decides about the side, not the one of the phone
            textAlignment = if (isBeside) View.TEXT_ALIGNMENT_VIEW_START else View.TEXT_ALIGNMENT_GRAVITY
            setTextSize(TypedValue.COMPLEX_UNIT_PX, if (place == HIDDEN) 0f else profile.iconTextSizePx.toFloat())
            isSingleLine = !isBeside
            maxLines = 1
            compoundDrawablePadding = if (isBeside) getGap(profile) else profile.iconDrawablePaddingPx
        }

        /** A name beside the icon may have a second line in a [view] with this [width], but only if no word has to be cut. */
        @JvmStatic
        fun chooseLines(view: BubbleTextView, width: Int) {
            val room = width - view.compoundPaddingLeft - view.compoundPaddingRight
            val words = view.text.split(' ')
            val lines = if (words.size > 1 && words.all { view.paint.measureText(it) <= room }) 2 else 1
            if (view.maxLines != lines) view.maxLines = lines
        }

        /**
         * Returns the width of the space that has the picture of the [view] in its middle and starts at the left. It is as
         * wide as the view itself while the picture is in the middle.
         */
        @JvmStatic
        fun getSpaceAroundIcon(view: View, iconSize: Int): Int {
            val width = view.measuredWidth
            if ((view as? NamedIcon)?.namePlace != BESIDE) return width
            val space = 2 * view.paddingStart + iconSize
            return if (view.layoutDirection == View.LAYOUT_DIRECTION_RTL) 2 * width - space else space
        }
    }
}

/** An app, a folder or an app pair on the home screen. */
interface NamedIcon {
    var namePlace: NamePlace
}
