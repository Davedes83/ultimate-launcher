package app.ultimatelauncher.icons

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader.TileMode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build

/**
 * An adaptive icon in the shape that the user chose. Without this, Android draws it in the shape of the phone. It can
 * also have a themed layer on versions of Android that don't know them.
 */
open class ShapedIcon @JvmOverloads constructor(
    background: Drawable?,
    foreground: Drawable?,
    private var themed: Drawable? = null,
    override val themedSource: Drawable? = null,
    override val isChosen: Boolean = false,
) : AdaptiveIconDrawable(background, foreground),
    ThemedVersion {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shape = Path(getMask())

    /** Both layers in one picture. It's drawn again after something changed. */
    private var picture: Bitmap? = null

    override val themedLayer get() = monochrome

    override fun getMonochrome(): Drawable? = themed

    override fun getIconMask() = shape

    override fun getOutline(outline: Outline) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            outline.setPath(shape)
        } else if (shape.isConvex) {
            outline.setConvexPath(shape)
        }
    }

    override fun getTransparentRegion() = null

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        // Only a part in the middle of the layers can be seen
        val halfWidth = (bounds.width() * LAYER_SIZE / 2).toInt()
        val halfHeight = (bounds.height() * LAYER_SIZE / 2).toInt()
        val centerX = bounds.width() / 2
        val centerY = bounds.height() / 2
        val layer = Rect(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight)
        listOf(background, foreground, themed).forEach { it?.bounds = layer }

        val matrix = Matrix()
        matrix.setScale(bounds.width() / MASK_SIZE, bounds.height() / MASK_SIZE)
        matrix.postTranslate(bounds.left.toFloat(), bounds.top.toFloat())
        getMask().transform(matrix, shape)
        paint.shader = null
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty) return
        if (paint.shader == null) {
            paint.shader = BitmapShader(drawLayers(bounds), TileMode.CLAMP, TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setTranslate(bounds.left.toFloat(), bounds.top.toFloat()) })
            }
        }
        canvas.drawPath(shape, paint)
    }

    private fun drawLayers(bounds: Rect): Bitmap {
        val bitmap = picture?.takeIf { it.width == bounds.width() && it.height == bounds.height() } 
            ?: Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
        picture = bitmap
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        background?.draw(canvas)
        foreground?.draw(canvas)
        return bitmap
    }

    override fun invalidateSelf() {
        paint.shader = null
        super.invalidateSelf()
    }

    override fun setAlpha(alpha: Int) {
        if (paint.alpha == alpha) return
        paint.alpha = alpha
        super.invalidateSelf()
    }

    override fun getAlpha() = paint.alpha

    override fun mutate(): Drawable {
        super.mutate()
        themed = themed?.mutate()
        return this
    }

    /** Null if one of the layers can't be copied. */
    override fun getConstantState(): ConstantState? {
        val layers = super.getConstantState() ?: return null
        val themedState = themed?.let { it.constantState ?: return null }
        return State(layers, themedState, themedSource, isChosen)
    }

    private class State(
        private val layers: ConstantState,
        private val themed: ConstantState?,
        private val themedSource: Drawable?,
        private val isChosen: Boolean,
    ) : ConstantState() {

        override fun newDrawable() = copy(layers.newDrawable(), themed?.newDrawable())

        override fun newDrawable(resources: Resources?) = copy(layers.newDrawable(resources), themed?.newDrawable(resources))

        private fun copy(icon: Drawable, themedLayer: Drawable?): Drawable {
            icon as AdaptiveIconDrawable
            return ShapedIcon(icon.background, icon.foreground, themedLayer, themedSource, isChosen)
        }

        override fun getChangingConfigurations() = layers.changingConfigurations or (themed?.changingConfigurations ?: 0)
    }

    companion object {
        private const val MASK_SIZE = 100f

        /** The size of the layers in relation to the icon. */
        private val LAYER_SIZE = 1 + 2 * getExtraInsetFraction()

        private fun getMask() = IconStyle.mask ?: AdaptiveIconDrawable(null, null).iconMask

        /** The same icon in the shape that the user chose, if it's an adaptive one. */
        @JvmStatic
        fun of(icon: Drawable): Drawable {
            // Some icons are more than a picture, for example clocks. They do it themselves.
            if (icon !is AdaptiveIconDrawable || icon.javaClass != AdaptiveIconDrawable::class.java) return icon
            return ShapedIcon(icon.background, icon.foreground, getThemedLayer(icon))
        }

        /** The layer for themed icons that the icon itself has. */
        @JvmStatic
        fun getThemedLayer(icon: Drawable): Drawable? = when {
            icon is ThemedVersion -> icon.themedLayer
            icon is AdaptiveIconDrawable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> icon.monochrome
            else -> null
        }
    }
}
