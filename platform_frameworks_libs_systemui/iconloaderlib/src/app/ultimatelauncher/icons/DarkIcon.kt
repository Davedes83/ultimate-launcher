package app.ultimatelauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import com.android.launcher3.icons.BitmapInfo
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Makes the dark version of an icon: the same symbol in its own colors, but on a black background. A white symbol gets
 * the color of the background that it was on, and a black one gets light, so that everything can be seen.
 */
object DarkIcon {
    /** Has to be another one whenever the icons look different, so that saved ones are made again. */
    const val VERSION = 2

    /** Returns the same [icon] if there's nothing to change: it's dark already, it's a photo, or the user chose it. */
    @JvmStatic
    fun of(icon: Drawable): Drawable {
        if (icon !is AdaptiveIconDrawable || icon is ThemedVersion && icon.isChosen) return icon
        // Clocks and others are more than a picture. They do it themselves.
        if (icon is BitmapInfo.Extender || icon !is ShapedIcon && icon.javaClass != AdaptiveIconDrawable::class.java) return icon
        val symbol = findSymbol(getPixels(icon.background), getPixels(icon.foreground)) ?: return icon
        return ShapedIcon(createBackground(), createPicture(symbol), ShapedIcon.getThemedLayer(icon))
    }

    /** Only the background changes, because the hands have to move. A dial stays the same, because the hands were made for it. */
    @JvmStatic
    fun ofClock(clock: AdaptiveIconDrawable): AdaptiveIconDrawable {
        val background = if (isDial(getPixels(clock.foreground))) createBackground() else cutOutDial(clock.background) ?: return clock
        return ShapedIcon(background, clock.foreground, ShapedIcon.getThemedLayer(clock))
    }

    /** Whether a layer has more than hands and numbers. */
    private fun isDial(pixels: IntArray) = VISIBLE.count { pixels[it].alpha > 200 } > VISIBLE.size * 0.4f

    /** The dial of a clock that has it in the background, on black. */
    private fun cutOutDial(background: Drawable?): Drawable? {
        val back = getPixels(background)
        val dial = IntArray(SIZE * SIZE)
        cutOut(back, dial) ?: return null
        if (back[0].luma < DARK || !isDial(dial)) return null
        val black = getPixels(createBackground())
        for (i in dial.indices) dial[i] = dial[i].over(black[i])
        return createPicture(dial)
    }

    private fun createPicture(pixels: IntArray): Drawable {
        @Suppress("DEPRECATION")
        return BitmapDrawable(Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888)).apply { isFilterBitmap = true }
    }

    private fun createBackground(): Drawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(TOP, BOTTOM))

    private fun getPixels(layer: Drawable?): IntArray {
        val pixels = IntArray(SIZE * SIZE)
        layer ?: return pixels
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val bounds = layer.copyBounds()
        layer.setBounds(0, 0, SIZE, SIZE)
        layer.draw(Canvas(bitmap))
        layer.bounds = bounds
        bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        bitmap.recycle()
        return pixels
    }

    /** The colors of the new symbol, or null if the icon has to stay the way it is. */
    private fun findSymbol(back: IntArray, layer: IntArray): IntArray? {
        val front = cutOutFrame(back, layer) ?: layer
        val coverage = front.getCoverage()
        // Some icons have everything in one layer. The symbol is what doesn't look like the edge then.
        if (coverage < 0.02f || coverage > 0.9f) cutOut(back, front) ?: return null
        val color = back.average()
        if (color.luma < DARK && color.chroma < 60) return null
        // Shapes that go up to the edge are the background, too. It wouldn't be the same icon without a part of it.
        if (EDGE.count { front[it].alpha > 200 } > EDGE.size * 0.4f) return null
        return front.also { recolor(it, back) }
    }

    /** What's in front can be a picture with a background of its own, in the same color as the one behind it. Returns null if not. */
    private fun cutOutFrame(back: IntArray, front: IntArray): IntArray? {
        val edge = VISIBLE.filter { front[it].alpha > 200 && isNextToGap(front, it) }
        if (edge.size < LEAST_EDGE) return null
        val color = edge.map { front[it] }.median()
        if (edge.count { front[it].distanceTo(color) < SAME && back[it].distanceTo(color) < SAME } < edge.size * 0.85f) return null
        val symbol = front.copyOf()
        cutOut(IntArray(front.size) { color }, symbol) ?: return null
        // Shadows around it stay black and see-through
        for (i in front.indices) if (front[i].alpha < symbol[i].alpha) symbol[i] = front[i]
        // Something white on white can only be seen because of its shadow
        return symbol.takeIf { it.getCoverage() > 0.02f }
    }

    private fun isNextToGap(front: IntArray, i: Int) = front[i - GAP].alpha <= 200 || front[i + GAP].alpha <= 200 || front[i - GAP * SIZE].alpha <= 200 || front[i + GAP * SIZE].alpha <= 200

    /** Separates a picture into its symbol and the background, if that has only one color. Returns null if not. */
    private fun cutOut(back: IntArray, front: IntArray): Unit? {
        for (i in front.indices) front[i] = front[i].over(back[i])
        val edge = EDGE.map { front[it] }
        val color = edge.median()
        if (edge.count { it.distanceTo(color) < SAME } < edge.size * 0.85f) return null
        for (i in front.indices) {
            val pixel = front[i]
            val opacity = ((pixel.distanceTo(color) - 8) / 56f).coerceIn(0f, 1f)
            fun without(channel: Int, behind: Int) = if (opacity == 0f) 0 else (behind + (channel - behind) / opacity).roundToInt().coerceIn(0, 255)
            front[i] = argb((opacity * 255).roundToInt(), without(pixel.red, color.red), without(pixel.green, color.green), without(pixel.blue, color.blue))
            back[i] = color
        }
        return Unit
    }

    private fun recolor(front: IntArray, back: IntArray) {
        val seen = VISIBLE.filter { front[it].alpha > 200 }
        if (seen.isEmpty()) return
        val light = seen.count { front[it].chroma < GRAY && front[it].luma > 180 } / seen.size.toFloat()
        val dark = seen.count { front[it].chroma < GRAY && front[it].luma < 90 } / seen.size.toFloat()
        val isDark = seen.sumOf { front[it].luma.toDouble() } / seen.size < 90
        val isInverted = isDark || dark > 0.3f
        val isTinted = light + dark > 0.75f && back.average().chroma > 40
        for (i in front.indices) {
            val pixel = front[i]
            val alpha = pixel.alpha
            if (alpha == 0) continue
            var red = pixel.red.toFloat()
            var green = pixel.green.toFloat()
            var blue = pixel.blue.toFloat()
            // Shadows can be see-through and stay black
            val solid = min(1f, alpha / 200f)
            if (isInverted) {
                // Dark blue becomes light blue. If only a part of the symbol is dark, its other colors stay.
                val part = if (isDark) solid else (1 - pixel.chroma / GRAY.toFloat()).coerceIn(0f, 1f) * solid
                val change = (255 - maxOf(red, green, blue) - minOf(red, green, blue)) * part
                red += change
                green += change
                blue += change
            }
            if (isTinted) {
                val tint = back[i].lighten()
                // Other colors in the symbol stay the same
                val part = (1.5f - pixel.chroma / GRAY.toFloat()).coerceIn(0f, 1f)
                red *= 1 - part + part * tint.red / 255f
                green *= 1 - part + part * tint.green / 255f
                blue *= 1 - part + part * tint.blue / 255f
            }
            val luma = getLuma(red, green, blue)
            if (luma < LEAST) {
                val more = (LEAST - luma) / (255 - luma) * solid * solid
                red += (255 - red) * more
                green += (255 - green) * more
                blue += (255 - blue) * more
            }
            front[i] = argb(alpha, red.toInt(), green.toInt(), blue.toInt())
        }
    }

    /** The same color, but it can be seen well on black. */
    private fun Int.lighten(): Int {
        val factor = max(1f, 225f / max(1, maxOf(red, green, blue)))
        val luma = luma * factor
        val white = if (luma < 110) (110 - luma) / (255 - luma) else 0f
        fun change(channel: Int) = (channel * factor).let { it + (255 - it) * white }.toInt().coerceAtMost(255)
        return argb(255, change(red), change(green), change(blue))
    }

    // Colors. These are called for each pixel, so they don't create objects.

    private val Int.alpha get() = this ushr 24
    private val Int.red get() = this shr 16 and 0xFF
    private val Int.green get() = this shr 8 and 0xFF
    private val Int.blue get() = this and 0xFF
    private val Int.luma get() = getLuma(red.toFloat(), green.toFloat(), blue.toFloat())
    private val Int.chroma get() = maxOf(red, green, blue) - minOf(red, green, blue)

    private fun getLuma(red: Float, green: Float, blue: Float) = 0.3f * red + 0.59f * green + 0.11f * blue

    private fun argb(alpha: Int, red: Int, green: Int, blue: Int) = (alpha shl 24) or (red shl 16) or (green shl 8) or blue

    private fun Int.distanceTo(other: Int) = maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue))

    private fun Int.over(behind: Int): Int {
        val opacity = alpha
        fun mix(front: Int, back: Int) = (front * opacity + back * (255 - opacity)) / 255
        return argb(255, mix(red, behind.red), mix(green, behind.green), mix(blue, behind.blue))
    }

    /** How much of what one sees is solid. */
    private fun IntArray.getCoverage() = VISIBLE.count { this[it].alpha > 200 } / VISIBLE.size.toFloat()

    private fun List<Int>.median(): Int {
        fun middle(channel: (Int) -> Int) = map(channel).sorted()[size / 2]
        return argb(255, middle { it.red }, middle { it.green }, middle { it.blue })
    }

    private fun IntArray.average(): Int {
        fun mean(channel: (Int) -> Int) = VISIBLE.sumOf { channel(this[it]) } / VISIBLE.size
        return argb(255, mean { it.red }, mean { it.green }, mean { it.blue })
    }

    /** Enough for the largest icons. The layers are larger than what one sees of them. */
    private const val SIZE = 432
    private const val RADIUS = SIZE / 3

    private const val TOP = 0xFF2E2E31.toInt()
    private const val BOTTOM = 0xFF0C0C0E.toInt()

    /** Backgrounds below this brightness are dark already. */
    private const val DARK = 50

    /** Colors that are closer than this look the same. */
    private const val SAME = 24

    /** The edge of a shape is this wide, and needs so many of the pixels in [VISIBLE]. */
    private const val GAP = 4
    private const val LEAST_EDGE = 50

    /** Colors with less than this look gray. */
    private const val GRAY = 48

    /** The least brightness that can be seen on the background. */
    private const val LEAST = 95f

    /** Some pixels in the part that one sees, which is enough to find out what an icon looks like. */
    private val VISIBLE = findPixels { it < RADIUS * RADIUS }

    /** Just inside of the smallest shape. */
    private val EDGE = findPixels { it > RADIUS * RADIUS * 0.85f && it < RADIUS * RADIUS * 0.97f }

    private fun findPixels(isWanted: (Int) -> Boolean): IntArray = (0 until SIZE * SIZE step 7).filter {
        val x = it % SIZE - SIZE / 2
        val y = it / SIZE - SIZE / 2
        isWanted(x * x + y * y)
    }.toIntArray()
}
