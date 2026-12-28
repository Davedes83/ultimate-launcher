package app.ultimatelauncher.fonts

import android.graphics.Typeface
import android.util.Log
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A font that the user can choose. The keys of the JSON are in the settings on the phones, so they have
 * to stay the same.
 */
sealed interface LauncherFont {
    /** The name without the thickness. */
    val family: String

    /** From 100, which is very thin, to 900. A normal text has 400. */
    val weight: Int
    val isItalic: Boolean

    /** The possible values of [weight]. */
    val weights: List<Int>
    val canBeItalic: Boolean get() = true

    /** The font with the thickness that's the closest one to [weight]. */
    fun with(weight: Int = this.weight, isItalic: Boolean = this.isItalic): LauncherFont

    fun toJson(): JSONObject

    companion object {
        const val REGULAR = 400
        const val BOLD = 700
        internal val ALL_WEIGHTS = (100..900 step 100).toList()

        fun parse(text: String): LauncherFont? = try {
            val json = JSONObject(text)
            when {
                json.has("variant") -> GoogleFont.parse(json)
                json.has("font") -> OwnFont.parse(json)
                json.has("axes") || json.has("resourceId") -> FlexFont.parse(json)
                json.has("family") -> PhoneFont.parse(json)
                else -> null
            }
        } catch (e: JSONException) {
            Log.w("LauncherFont", "Can't read a saved font", e)
            null
        }
    }
}

/**
 * The font of the launcher. It's a single file that can have any shape.
 *
 * @property width in percent.
 * @property roundness from 0 to 100, for the ends of the lines.
 * @property grade from 0 to 100. This also makes it thicker, but the text doesn't need more space.
 * @property opticalSize is the size of the text that the shapes are made for.
 */
data class FlexFont(
    override val weight: Int = LauncherFont.REGULAR,
    val width: Int = 100,
    val roundness: Int = 100,
    val grade: Int = 0,
    override val isItalic: Boolean = false,
    val opticalSize: Int? = null,
) : LauncherFont {
    override val family get() = NAME
    override val weights get() = LauncherFont.ALL_WEIGHTS

    /** The names of the axes are part of the font. */
    val axes: Map<String, Int>
        get() = buildMap {
            put("wght", weight)
            put("wdth", width)
            put("ROND", roundness)
            put("GRAD", grade)
            if (isItalic) put("slnt", SLANT)
            opticalSize?.let { put("opsz", it) }
        }

    override fun with(weight: Int, isItalic: Boolean) = copy(weight = weight.coerceIn(1, 1000), isItalic = isItalic)

    override fun toJson(): JSONObject = JSONObject().put("family", NAME).put("axes", JSONObject(axes))

    companion object {
        const val NAME = "Google Sans Flex"
        const val SLANT = -10
        val WIDTHS = 25..150

        fun parse(json: JSONObject): FlexFont {
            val axes = json.optJSONObject("axes") ?: JSONObject()
            fun read(name: String, default: Int) = axes.optDouble(name, default.toDouble()).toInt()
            return FlexFont(
                weight = read("wght", LauncherFont.REGULAR),
                width = read("wdth", 100),
                roundness = read("ROND", 0),
                grade = read("GRAD", 0),
                isItalic = read("slnt", 0) != 0,
                opticalSize = if (axes.has("opsz")) read("opsz", 14) else null,
            )
        }
    }
}

/** A font of Android. "sans-serif" is the one that the user has chosen in the settings of the phone. */
data class PhoneFont(override val family: String = DEFAULT, override val weight: Int = LauncherFont.REGULAR, override val isItalic: Boolean = false) : LauncherFont {
    override val weights get() = LauncherFont.ALL_WEIGHTS

    override fun with(weight: Int, isItalic: Boolean) = copy(weight = weight.coerceIn(100, 900), isItalic = isItalic)

    override fun toJson(): JSONObject = JSONObject().put("family", family).put("weight", weight).put("italic", isItalic)

    companion object {
        const val DEFAULT = "sans-serif"
        private const val OLD_MEDIUM = "sans-serif-medium"

        fun parse(json: JSONObject): PhoneFont {
            val family = json.getString("family")
            // Older versions saved this instead of the thickness
            val style = json.optInt("style", Typeface.NORMAL)
            val oldWeight = if (style and Typeface.BOLD != 0) LauncherFont.BOLD else LauncherFont.REGULAR
            return if (family == OLD_MEDIUM) {
                PhoneFont(DEFAULT, 500)
            } else {
                PhoneFont(family, json.optInt("weight", oldWeight), json.optBoolean("italic", style and Typeface.ITALIC != 0))
            }
        }
    }
}

/**
 * A font of the Google Fonts website. The Play services download it.
 *
 * @property variant is the thickness, with "italic" at the end for italic letters. "regular" is 400.
 * @property variants are all that the family has.
 */
data class GoogleFont(override val family: String, val variant: String = REGULAR, val variants: List<String> = emptyList()) : LauncherFont {
    override val weight get() = getWeight(variant)
    override val isItalic get() = isItalic(variant)
    override val weights get() = variants.map(::getWeight).distinct().sorted().ifEmpty { listOf(weight) }
    override val canBeItalic get() = variants.any(::isItalic) && !variants.all(::isItalic)

    override fun with(weight: Int, isItalic: Boolean): GoogleFont {
        val possible = variants.filter { isItalic(it) == isItalic }.ifEmpty { variants }
        // The thicker one if two are equally close
        val best = possible.sortedByDescending(::getWeight).minByOrNull { abs(getWeight(it) - weight) }
        return if (best == null) this else copy(variant = best)
    }

    override fun toJson(): JSONObject = JSONObject().put("family", family).put("variant", variant).put("variants", JSONArray(variants))

    companion object {
        private const val REGULAR = "regular"
        private const val ITALIC = "italic"

        fun parse(json: JSONObject): GoogleFont {
            val variants = json.optJSONArray("variants") ?: JSONArray()
            return GoogleFont(json.getString("family"), json.getString("variant"), List(variants.length(), variants::getString))
        }

        private fun getWeight(variant: String) = variant.removeSuffix(ITALIC).toIntOrNull() ?: LauncherFont.REGULAR

        private fun isItalic(variant: String) = variant.endsWith(ITALIC)
    }
}

/** A file that the user added. Android makes the letters thicker or italic if the file doesn't have that. */
data class OwnFont(val fileName: String, override val weight: Int = LauncherFont.REGULAR, override val isItalic: Boolean = false) : LauncherFont {
    override val family get() = fileName.substringBeforeLast('.')
    override val weights get() = listOf(LauncherFont.REGULAR, LauncherFont.BOLD)

    override fun with(weight: Int, isItalic: Boolean) = copy(weight = if (weight < 600) LauncherFont.REGULAR else LauncherFont.BOLD, isItalic = isItalic)

    override fun toJson(): JSONObject = JSONObject().put("font", fileName).put("weight", weight).put("italic", isItalic)

    companion object {
        fun parse(json: JSONObject) = OwnFont(json.getString("font"), json.optInt("weight", LauncherFont.REGULAR), json.optBoolean("italic"))
    }
}
