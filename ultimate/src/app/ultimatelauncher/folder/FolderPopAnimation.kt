package app.ultimatelauncher.folder

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.View
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.settings.UltimateSettings
import com.android.app.animation.Interpolators
import com.android.launcher3.folder.Folder
import com.android.launcher3.folder.FolderAnimationCreator
import com.android.launcher3.views.BaseDragLayer

/** Lets a folder grow out of its icon, for icons where the apps aren't in the usual grid. */
class FolderPopAnimation(private val folder: Folder) : FolderAnimationCreator {

    override fun createAnimatorSet(isOpening: Boolean): AnimatorSet {
        val icon = folder.folderIcon
        val lp = folder.layoutParams as BaseDragLayer.LayoutParams
        icon.previewItemManager.recomputePreviewDrawingParams()

        val start = Rect()
        icon.getPreviewBounds(start)
        val iconPosition = Rect()
        val iconScale = icon.getActivity().dragLayer.getDescendantRectRelativeToSelf(icon, iconPosition)
        val centerX = iconPosition.left + start.exactCenterX() * iconScale
        val centerY = iconPosition.top + start.exactCenterY() * iconScale
        // Then it only fades in and out where it is
        val isCalm = LessMotion.isOn(folder.context)
        val scale = if (isCalm) 1f else maxOf(start.width() * iconScale / lp.width, start.height() * iconScale / lp.height).coerceIn(0.1f, 0.9f)
        val x = if (isCalm) 0f else centerX - (lp.x + lp.width / 2f)
        val y = if (isCalm) 0f else centerY - (lp.y + lp.height / 2f)

        (folder.background as? GradientDrawable)?.setColor(LauncherColors.folder(folder.context))
        folder.pivotX = lp.width / 2f
        folder.pivotY = lp.height / 2f

        fun animate(property: android.util.Property<View, Float>, closed: Float, open: Float) = if (isOpening) {
            ObjectAnimator.ofFloat(folder, property, closed, open)
        } else {
            ObjectAnimator.ofFloat(folder, property, open, closed)
        }

        val speed = UltimateSettings.get(folder.context).folderAnimationSpeed.value
        val length = ((if (isOpening) OPEN_DURATION else CLOSE_DURATION) + speed.extraTime).toLong()
        val fade = animate(View.ALPHA, 0f, 1f).apply {
            duration = if (isCalm) length / 2 else length / 3
            if (!isOpening) startDelay = length - duration
            interpolator = Interpolators.LINEAR
        }
        val moves = listOf(
            animate(View.SCALE_X, scale, 1f),
            animate(View.SCALE_Y, scale, 1f),
            animate(View.TRANSLATION_X, x, 0f),
            animate(View.TRANSLATION_Y, y, 0f),
        ).onEach {
            it.duration = length
            it.interpolator = if (isOpening) Interpolators.EMPHASIZED_DECELERATE else Interpolators.EMPHASIZED_ACCELERATE
        }
        return AnimatorSet().apply {
            playTogether(moves + fade)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    folder.scaleX = 1f
                    folder.scaleY = 1f
                    folder.translationX = 0f
                    folder.translationY = 0f
                    folder.alpha = 1f
                }
            })
        }
    }

    companion object {
        private const val OPEN_DURATION = 380
        private const val CLOSE_DURATION = 260
    }
}
