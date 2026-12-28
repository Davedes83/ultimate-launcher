package app.ultimatelauncher.gestures

import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.ultimatelauncher.folder.FolderCover
import app.ultimatelauncher.folder.RoundFolderView
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherState
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import kotlin.math.abs

/**
 * Swipes on one icon of the home screen, which can have an action for each direction. The icon follows the finger a
 * little, and the action starts when the finger is lifted.
 *
 * @param item the name of the icon in the settings, see [ofApp] and [ofFolder].
 */
class IconSwipe private constructor(private val view: View, private val item: String) {

    private val settings = UltimateSettings.get(view.context)
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private val minFling = ViewConfiguration.get(view.context).scaledMinimumFlingVelocity * 2
    private val density = view.resources.displayMetrics.density

    private var startX = 0f
    private var startY = 0f
    private var isFollowing = false
    private var isVertical: Boolean? = null
    private var velocity: VelocityTracker? = null
    private val springs = mutableMapOf<DynamicAnimation.ViewProperty, SpringAnimation>()

    /** If a swipe up or down, or one to the side, does something. The launcher doesn't scroll there then. */
    fun hasAction(vertical: Boolean) = Direction.entries.any { it.isVertical == vertical && hasAction(it) }

    private fun hasAction(direction: Direction): Boolean {
        val launcher = view.context.launcherNullable ?: return false
        if (launcher.isInState(LauncherState.EDIT_MODE)) return false
        return getAction(direction) != SimpleAction.NOTHING || opensFolder(direction)
    }

    private fun getAction(direction: Direction) = settings.getIconAction(item, direction).value

    /** A tap on a folder that looks like its first app opens that app. */
    private fun opensFolder(direction: Direction) = direction == Direction.SWIPE_UP && view is FolderIcon && FolderCover.findApp(view) != null

    /** Returns true if the finger was lifted after a swipe. The icon has to forget the touch then. */
    fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.rawX
                startY = ev.rawY
                isVertical = null
                isFollowing = hasAction(vertical = true) || hasAction(vertical = false)
                if (isFollowing) velocity = VelocityTracker.obtain()
            }

            MotionEvent.ACTION_MOVE -> if (isFollowing) follow(ev)

            MotionEvent.ACTION_UP -> if (isFollowing) return finish(ev)

            // More fingers are a gesture of the home screen
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> stop()
        }
        return false
    }

    private fun follow(ev: MotionEvent) {
        track(ev)
        val x = ev.rawX - startX
        val y = ev.rawY - startY
        val vertical = isVertical ?: run {
            if (maxOf(abs(x), abs(y)) < slop) return
            val goesUpOrDown = abs(y) > abs(x)
            if (!hasAction(getDirection(goesUpOrDown, x, y))) return stop()
            // Otherwise a slow swipe opens the menu of the icon
            view.cancelLongPress()
            springs.values.forEach { it.cancel() }
            goesUpOrDown.also { isVertical = it }
        }
        val way = if (hasAction(getDirection(vertical, x, y))) (if (vertical) y else x) else 0f
        val shift = (way * FOLLOW).coerceIn(-MAX_SHIFT_DP * density, MAX_SHIFT_DP * density)
        if (vertical) view.translationY = shift else view.translationX = shift
    }

    /** The view moves with the finger, so its own coordinates would be wrong. */
    private fun track(ev: MotionEvent) {
        val moved = MotionEvent.obtain(ev)
        moved.setLocation(ev.rawX, ev.rawY)
        velocity?.addMovement(moved)
        moved.recycle()
    }

    private fun finish(ev: MotionEvent): Boolean {
        val vertical = isVertical
        val x = ev.rawX - startX
        val y = ev.rawY - startY
        val speed = velocity?.run {
            computeCurrentVelocity(1000)
            if (vertical == true) yVelocity else xVelocity
        } ?: 0f
        stop(speed)
        if (vertical == null) return false
        val way = if (vertical) y else x
        val isFling = abs(speed) > minFling
        // The finger can go back to change its mind
        val isBack = isFling && speed * way < 0
        if (isBack || abs(way) < (if (isFling) FLING_DP else DISTANCE_DP) * density) return false
        val direction = getDirection(vertical, x, y)
        if (!hasAction(direction)) return false
        run(direction)
        return true
    }

    private fun getDirection(vertical: Boolean, x: Float, y: Float) = when {
        vertical -> if (y < 0) Direction.SWIPE_UP else Direction.SWIPE_DOWN
        else -> if (x < 0) Direction.SWIPE_LEFT else Direction.SWIPE_RIGHT
    }

    private fun run(direction: Direction) {
        val action = getAction(direction)
        if (action != SimpleAction.NOTHING) {
            view.context.launcherNullable?.gestures?.run(action, view, vibrates = true)
        } else if (view is FolderIcon) {
            val folder = view.folder ?: return
            if (!folder.isOpen && !folder.isDestroyed && !RoundFolderView.open(view)) folder.animateOpen()
        }
    }

    private fun stop(speed: Float = 0f) {
        isFollowing = false
        velocity?.recycle()
        velocity = null
        if (isVertical == true) springBack(DynamicAnimation.TRANSLATION_Y, speed)
        if (isVertical == false) springBack(DynamicAnimation.TRANSLATION_X, speed)
        isVertical = null
    }

    private fun springBack(property: DynamicAnimation.ViewProperty, speed: Float) {
        val limit = MAX_SPEED_DP * density
        springs.getOrPut(property) {
            SpringAnimation(view, property, 0f).apply {
                spring.stiffness = SpringForce.STIFFNESS_MEDIUM
                spring.dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
            }
        }.setStartVelocity((speed * FOLLOW).coerceIn(-limit, limit)).start()
    }

    /** Puts the icon back to its place at once. */
    fun reset() {
        isFollowing = false
        isVertical = null
        velocity?.recycle()
        velocity = null
        springs.values.forEach { it.cancel() }
    }

    companion object {
        private const val FOLLOW = 0.12f
        private const val MAX_SHIFT_DP = 10f
        private const val MAX_SPEED_DP = 400f
        private const val DISTANCE_DP = 32
        private const val FLING_DP = 16

        /** Null for something that can't be swiped. The [old] one stays if it's for the same app. */
        @JvmStatic
        fun ofApp(view: View, app: ComponentKey?, old: IconSwipe?): IconSwipe? = app?.toString()?.let { item -> old?.takeIf { it.item == item } ?: IconSwipe(view, item) }

        @JvmStatic
        fun ofFolder(view: FolderIcon): IconSwipe? = if (view.mInfo.container == ItemInfo.NO_ID || view.outerFolder != null) null else IconSwipe(view, getFolderItem(view.mInfo.id))

        fun getFolderItem(folderId: Int) = "$FOLDER$folderId"

        /** The number of the folder if [item] is one. */
        fun findFolder(item: String): Int? = if (item.startsWith(FOLDER)) item.removePrefix(FOLDER).toIntOrNull() else null

        private const val FOLDER = "folder "
    }
}
