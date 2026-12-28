package app.ultimatelauncher.pageeffects

import android.content.Context
import androidx.annotation.AnimRes
import com.android.launcher3.R
import com.android.launcher3.Utilities

/**
 * The [PageEffect]s for the windows of this launcher, so one of its pages can come and go like a page of the home screen.
 * Android ignores them for the windows of other apps, unless the launcher came with the phone.
 *
 * Android can move, resize, turn and fade a window, but it can't turn it in depth. For those effects the window gets as
 * narrow as a page looks at that angle.
 */
class WindowEffect private constructor(@param:AnimRes val open: Int, @param:AnimRes val close: Int) {
    companion object {
        /** For what is in the place before the first page. */
        fun forPageBefore(context: Context) = find(PageEffect.getChosen(context), Utilities.isRtl(context.resources))

        /** For the home screen, while something else is in that place. */
        fun forHome(context: Context) = find(PageEffect.getChosen(context), !Utilities.isRtl(context.resources))

        private fun find(effect: PageEffect, isRight: Boolean) = when (effect) {
            PageEffect.CUBE -> pick(isRight, R.anim.page_cube_in_left, R.anim.page_cube_out_left, R.anim.page_cube_in_right, R.anim.page_cube_out_right)
            PageEffect.STACK -> pick(isRight, R.anim.page_stack_in_left, R.anim.page_stack_out_left, R.anim.page_slide_in_right, R.anim.page_slide_out_right)
            PageEffect.ZOOM -> pick(isRight, R.anim.page_zoom_in_left, R.anim.page_zoom_out_left, R.anim.page_zoom_in_right, R.anim.page_zoom_out_right)
            PageEffect.TILT -> pick(isRight, R.anim.page_tilt_in_left, R.anim.page_tilt_out_left, R.anim.page_tilt_in_right, R.anim.page_tilt_out_right)
            PageEffect.WHEEL -> pick(isRight, R.anim.page_wheel_in_left, R.anim.page_wheel_out_left, R.anim.page_wheel_in_right, R.anim.page_wheel_out_right)
            PageEffect.ACCORDION -> pick(isRight, R.anim.page_accordion_in_left, R.anim.page_accordion_out_left, R.anim.page_accordion_in_right, R.anim.page_accordion_out_right)
            PageEffect.SLIDE -> pick(isRight, R.anim.page_slide_in_left, R.anim.page_slide_out_left, R.anim.page_slide_in_right, R.anim.page_slide_out_right)
            PageEffect.FADE -> WindowEffect(R.anim.page_fade_in, R.anim.page_fade_out)
            PageEffect.FLIP -> WindowEffect(R.anim.page_flip_in, R.anim.page_flip_out)
        }

        private fun pick(isRight: Boolean, @AnimRes openLeft: Int, @AnimRes closeLeft: Int, @AnimRes openRight: Int, @AnimRes closeRight: Int) =
            if (isRight) WindowEffect(openRight, closeRight) else WindowEffect(openLeft, closeLeft)
    }
}
