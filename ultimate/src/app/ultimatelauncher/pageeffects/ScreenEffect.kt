package app.ultimatelauncher.pageeffects

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Matrix
import android.view.View
import kotlin.math.abs

/**
 * Moves a view that is as large as the screen like a page of the home screen. That is the home screen as a whole, and the
 * page that opens next to it.
 *
 * It only changes how the [view] is drawn. If the view itself moved, its touches would move along, and the pages couldn't
 * tell any more how far the finger is.
 */
class ScreenEffect(private val view: View) {
    private val transform = PageTransform()
    private val camera = Camera().apply { setLocation(0f, 0f, -PageEffectController.CAMERA_DISTANCE_INCHES) }
    private val matrix = Matrix()
    private var isMoved = false

    /** How far everything is moved to the right, without the turning and resizing. */
    var shift = 0f
        private set

    /** For the [view] as a whole. */
    var alpha = 1f
        private set

    /** @param position 0 is where the view belongs, -1 is one screen to the left and 1 is one to the right. */
    fun moveTo(position: Float) {
        val width = view.width.toFloat()
        transform.set(PageEffect.getChosen(view.context), position, width)
        isMoved = position != 0f
        shift = position * width + transform.translationX
        alpha = if (abs(position) >= 1f) 0f else transform.alpha

        // The same steps as for a view with these properties
        val pivotX = width * transform.pivotX
        val pivotY = view.height * transform.pivotY
        camera.save()
        camera.rotateY(transform.rotationY)
        camera.rotateZ(-transform.rotation)
        camera.getMatrix(matrix)
        camera.restore()
        matrix.preScale(transform.scaleX, transform.scaleY)
        matrix.preTranslate(-pivotX, -pivotY)
        matrix.postTranslate(pivotX + shift, pivotY)
        view.invalidate()
    }

    /** Call this before the [view] draws its content. */
    fun apply(canvas: Canvas) {
        if (isMoved) canvas.concat(matrix)
    }
}
