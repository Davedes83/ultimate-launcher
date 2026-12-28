package app.ultimatelauncher.pageeffects

import kotlin.math.abs

/**
 * The look of a page at one moment of a swipe.
 *
 * Everything here is relative to where a plain slide would put the page. One instance is reused for
 * every frame, so scrolling doesn't create objects.
 */
class PageTransform {
    var translationX = 0f
        private set
    var scaleX = 1f
        private set
    var scaleY = 1f
        private set

    /** Turn around the vertical axis, in degrees. */
    var rotationY = 0f
        private set

    /** Turn in the plane of the screen, in degrees. */
    var rotation = 0f
        private set
    var alpha = 1f
        private set

    /** The point to turn and scale around, as a fraction of the page size. */
    var pivotX = 0.5f
        private set
    var pivotY = 0.5f
        private set

    /**
     * @param position where the page is: 0 is in the middle of the screen, -1 is one page to the
     *   left and 1 is one page to the right.
     * @param pageDistance the distance between two pages, in pixels.
     */
    fun set(effect: PageEffect, position: Float, pageDistance: Float) {
        reset()
        val distance = abs(position)
        // A page that is out of sight has to look normal, because other screens can show it.
        if (distance >= 1f) return

        when (effect) {
            PageEffect.SLIDE -> Unit

            // Two sides of a box, joined at the edge between the pages
            PageEffect.CUBE -> {
                pivotAtSharedEdge(position)
                rotationY = 90f * position
            }

            // The left page stays behind while the right page slides over it
            PageEffect.STACK -> if (position < 0f) {
                stayInPlace(position, pageDistance)
                scale(1f - 0.25f * distance)
                alpha = 1f - distance
            }

            PageEffect.ZOOM -> {
                scale(1f - 0.4f * distance)
                alpha = 1f - 0.6f * distance
            }

            PageEffect.FADE -> {
                stayInPlace(position, pageDistance)
                alpha = 1f - distance
            }

            PageEffect.TILT -> {
                pivotAtSharedEdge(position)
                rotationY = -35f * position
            }

            // The pages are the front and back of one card
            PageEffect.FLIP -> {
                stayInPlace(position, pageDistance)
                rotationY = 180f * position
                alpha = if (distance < 0.5f) 1f else 0f
            }

            PageEffect.WHEEL -> {
                pivotY = 1f
                rotation = 18f * position
            }

            // The pages fold together towards the sides of the screen
            PageEffect.ACCORDION -> {
                pivotAtSharedEdge(position)
                scaleX = 1f - distance
            }
        }
    }

    fun reset() {
        translationX = 0f
        scale(1f)
        rotationY = 0f
        rotation = 0f
        alpha = 1f
        pivotX = 0.5f
        pivotY = 0.5f
    }

    private fun scale(scale: Float) {
        scaleX = scale
        scaleY = scale
    }

    private fun stayInPlace(position: Float, pageDistance: Float) {
        translationX = -position * pageDistance
    }

    private fun pivotAtSharedEdge(position: Float) {
        pivotX = if (position < 0f) 1f else 0f
    }
}
