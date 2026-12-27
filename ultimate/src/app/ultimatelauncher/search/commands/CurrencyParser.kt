package app.ultimatelauncher.search.commands

import java.util.Locale

/** Reads "45 usd in eur", "$20" or "r100 to dollars". It doesn't use Android. */
object CurrencyParser {

    data class Query(val amount: Double, val from: String, val to: String)

    /** The currencies that the European Central Bank has rates for. */
    val CODES = setOf(
        "AUD", "BRL", "CAD", "CHF", "CNY", "CZK", "DKK", "EUR", "GBP", "HKD", "HUF", "IDR", "ILS", "INR", "ISK",
        "JPY", "KRW", "MXN", "MYR", "NOK", "NZD", "PHP", "PLN", "RON", "SEK", "SGD", "THB", "TRY", "USD", "ZAR",
    )

    private val NAMES = mapOf(
        "$" to "USD", "dollar" to "USD", "dollars" to "USD", "us$" to "USD", "a$" to "AUD",
        "€" to "EUR", "euro" to "EUR", "euros" to "EUR",
        "£" to "GBP", "pound" to "GBP", "pounds" to "GBP", "quid" to "GBP",
        "rand" to "ZAR", "rands" to "ZAR", "yen" to "JPY", "¥" to "JPY", "yuan" to "CNY",
        "₹" to "INR", "rupee" to "INR", "rupees" to "INR", "franc" to "CHF", "francs" to "CHF",
        "zloty" to "PLN", "real" to "BRL", "reais" to "BRL", "won" to "KRW", "₩" to "KRW", "baht" to "THB",
    )

    /** What people write in front of the amount in their own country. */
    private val HOME_SYMBOLS = mapOf("r" to "ZAR", "rs" to "INR", "kr" to "SEK", "rm" to "MYR")

    private const val NUMBER = """(\d{1,3}(?:[ ,]\d{3})+(?:\.\d+)?|\d+(?:[.,]\d+)?)"""
    private const val NAME = """([a-z]+\$?|[$€£¥₹₩])"""
    private val AMOUNT_FIRST = Regex("""$NUMBER\s*$NAME(?:\s+(?:in|to|into|as)\s+$NAME)?""")
    private val NAME_FIRST = Regex("""$NAME\s*$NUMBER(?:\s+(?:in|to|into|as)\s+$NAME)?""")

    /** Without a second currency it converts to [home], the currency where the user is. */
    fun parse(query: String, home: String): Query? {
        val text = query.trim().lowercase(Locale.ROOT)
        AMOUNT_FIRST.matchEntire(text)?.let { match ->
            val (number, from, to) = match.destructured
            return create(number, from, to, home)
        }
        NAME_FIRST.matchEntire(text)?.let { match ->
            val (from, number, to) = match.destructured
            return create(number, from, to, home)
        }
        return null
    }

    private fun create(number: String, fromName: String, toName: String, home: String): Query? {
        // "10 pounds" is more likely to be a weight, unless there's another currency
        if (toName.isEmpty() && fromName.startsWith("pound")) return null
        val from = getCode(fromName, home) ?: return null
        val to = if (toName.isEmpty()) home else getCode(toName, home) ?: return null
        if (from == to || to !in CODES) return null
        // "1,000" and "1 000" are thousands, "1,5" isn't
        val isGrouped = Regex("""\d{1,3}(?:[ ,]\d{3})+(?:\.\d+)?""").matches(number)
        val amount = (if (isGrouped) number.replace(Regex("[ ,]"), "") else number.replace(',', '.')).toDoubleOrNull() ?: return null
        return Query(amount, from, to)
    }

    private fun getCode(name: String, home: String): String? {
        val code = name.uppercase(Locale.ROOT)
        return code.takeIf { it in CODES } ?: NAMES[name] ?: HOME_SYMBOLS[name]?.takeIf { it == home }
    }
}
