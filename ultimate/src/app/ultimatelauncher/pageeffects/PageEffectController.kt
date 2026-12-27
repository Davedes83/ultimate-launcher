package app.ultimatelauncher.pageeffects

import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.Workspace

/**
 * Applies the chosen [PageEffect] to the home screen pages.
 *
 * It moves the container with the icons and widgets, not the page itself, because the launcher moves
 * pages for wrap-around scrolling and state changes. That container is also a hardware layer during a
 * swipe, so nothing has to be redrawn. During an effect the pages may draw outside of their usual place.
 */
class PageEffectController(private val workspace: Workspace<*>) {

    private val transform = PageTransform()
    private val cameraDistance = CAMERA_DISTANCE_DP * workspace.resources.displayMetrics.density
    private var applied = false

    /** Updates one page. [scrollProgress] is positive when the page is to the left of the middle. */
    fun apply(page: CellLayout, effect: PageEffect, scrollProgress: Float, pageDistance: Int) {
        transform.set(effect, -scrollProgress, pageDistance.toFloat())
        applied = true
        workspace.clipChildren = false
        applyTransform(page)
    }

    fun reset() {
        if (!applied) return
        applied = false
        // While several pages are visible, the launcher itself lets them draw outside of their place
        workspace.clipChildren =
            !Launcher.getLauncher(workspace.context).stateManager.state.hasFlag(LauncherState.FLAG_MULTI_PAGE)
        transform.reset()
        for (i in 0 until workspace.childCount) {
            (workspace.getChildAt(i) as? CellLayout)?.let(::applyTransform)
        }
    }

    private fun applyTransform(page: CellLayout) {
        // The page's own alpha: the container's alpha belongs to the launcher's state changes.
        page.alpha = transform.alpha
        // Otherwise Android draws a page that is partly transparent only where it would be without the effect
        if (page.hasOverlappingRendering) {
            page.forceHasOverlappingRendering(false)
            // Android only looks at that while it draws the page itself
            page.invalidate()
        }
        page.shortcutsAndWidgets.run {
            pivotX = page.width * transform.pivotX - left
            pivotY = page.height * transform.pivotY - top
            cameraDistance = this@PageEffectController.cameraDistance
            translationX = transform.translationX
            scaleX = transform.scaleX
            scaleY = transform.scaleY
            rotationY = transform.rotationY
            rotation = transform.rotation
        }
    }

    companion object {
        /** Far away, so that a page that turns doesn't get much higher than the screen. */
        const val CAMERA_DISTANCE_INCHES = 25f
        private const val CAMERA_DISTANCE_DP = CAMERA_DISTANCE_INCHES * 160
    }
}
