package app.ultimatelauncher.glance.cards

import app.ultimatelauncher.online.toFahrenheit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Puts together what Google's widget tells about the weather and what is missing there. It doesn't use Android. */
internal object GoogleWeather {
    private val TEMPERATURE = Regex("""([-\u2212]?)\s*(\d+)\s*°\s*([CF]?)""")
    private val EDGES = charArrayOf(' ', ',', '.', ';', ':', '-', '\u00b7', '\u2013', '\n')

    /** Returns the [description] without a temperature in it. */
    fun findWords(description: String): String = description.replace(TEMPERATURE, "").trim(*EDGES).takeIf { text -> text.any { it.isLetter() } && text.none { it.isDigit() } }.orEmpty()

    /**
     * For example "Partly cloudy, 23° / 19°". Everything can be missing.
     *
     * @param now is the temperature in the widget, for example "21°C".
     * @param high and [low] are in degrees Celsius. They're from another service, so the temperature can be outside of them.
     * @param usesFahrenheit counts if the widget doesn't say it itself.
     */
    fun describe(words: String, now: String, high: Double?, low: Double?, usesFahrenheit: Boolean): String {
        val match = TEMPERATURE.find(now)
        if (high == null || low == null || match == null) return words
        val (sign, digits, unit) = match.destructured
        val current = digits.toInt() * if (sign.isEmpty()) 1 else -1
        val isFahrenheit = if (unit.isEmpty()) usesFahrenheit else unit == "F"
        fun convert(celsius: Double) = (if (isFahrenheit) toFahrenheit(celsius) else celsius).roundToInt()
        val range = "${max(convert(high), current)}° / ${min(convert(low), current)}°"
        return if (words.isEmpty()) range else "$words, $range"
    }
}
