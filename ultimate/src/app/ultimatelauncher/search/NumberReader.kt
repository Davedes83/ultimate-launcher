package app.ultimatelauncher.search

import java.math.BigDecimal

/** Reads numbers the way people write them. It doesn't use Android. */
object NumberReader {

    /** What can be a number, for a [Regex]. Use [read] to find out. */
    const val PATTERN = """\d{1,3}(?: \d{3})+(?:[.,]\d+)?|\d+(?:[.,]\d+)*"""

    private val SPACED = Regex("""\d{1,3}(?: \d{3})+(?:[.,]\d+)?""")

    /** "1,234.5" and "1.234,5" mean the same, but not in the same country. "1 234" is clear everywhere. */
    fun read(number: String, decimalSeparator: Char): BigDecimal? {
        if (SPACED.matches(number)) return number.replace(" ", "").replace(',', '.').toBigDecimalOrNull()
        val groups = if (decimalSeparator == ',') '.' else ','
        val isGrouped = Regex("""\d{1,3}(\$groups\d{3})+(\$decimalSeparator\d+)?""").matches(number)
        val plain = when {
            isGrouped -> number.replace(groups.toString(), "").replace(decimalSeparator, '.')
            number.count { it == '.' || it == ',' } <= 1 -> number.replace(',', '.')
            else -> return null
        }
        return plain.toBigDecimalOrNull()
    }
}
