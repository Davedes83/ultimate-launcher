package app.ultimatelauncher.colors

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.get

/** How many pixels it looks at in each direction. */
private const val SAMPLES = 16

/** The color of the whole picture if one could mix it. */
val Bitmap.averageColor: Int
    get() {
        val colors = List(SAMPLES * SAMPLES) { this[middle(it % SAMPLES, width), middle(it / SAMPLES, height)] }
        fun mix(part: (Int) -> Int) = colors.sumOf(part) / colors.size
        return Color.argb(mix(Color::alpha), mix(Color::red), mix(Color::green), mix(Color::blue))
    }

/** The middle of the part with this [index]. */
private fun middle(index: Int, length: Int) = length * (2 * index + 1) / (2 * SAMPLES)
