package app.ultimatelauncher.glance.cards

/** Finds the weather in what Google's widget tells. It doesn't use Android. */
internal object GoogleWeather {
    private val TEMPERATURE = Regex("""([-\u2212]?)\s*(\d+)\s*°\s*([CF]?)""")
    private val EDGES = charArrayOf(' ', ',', '.', ';', ':', '-', '\u00b7', '\u2013', '\n')

    /** Returns the [description] without a temperature in it. */
    fun findWords(description: String): String = description.replace(TEMPERATURE, "").trim(*EDGES).takeIf { text -> text.any { it.isLetter() } && text.none { it.isDigit() } }.orEmpty()
}
