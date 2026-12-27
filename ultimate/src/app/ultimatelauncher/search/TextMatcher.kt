package app.ultimatelauncher.search

import java.text.Normalizer
import java.util.Locale

/**
 * Compares what was typed with names. It ignores capitals and accents, and with [allowsTypos] also a
 * wrong, missing or extra letter. It doesn't use Android, so it can be tested on a PC.
 */
class TextMatcher(query: String, private val allowsTypos: Boolean = false) {

    /** A name, split into words once, so it can be compared often. */
    class Name(text: String) {
        internal val words = splitWords(text)
        internal val joined = words.joinToString("")
        internal val initials = words.map { it.first() }.joinToString("")
    }

    private val words = splitWords(query, atCapitals = false)
    private val joined = words.joinToString("")
    val isEmpty get() = joined.isEmpty()

    /** How well [name] fits: 0 is the best. Null if it doesn't fit. */
    fun rate(name: Name): Int? = when {
        joined.isEmpty() || name.joined.isEmpty() -> null
        name.joined == joined -> EXACT
        name.joined.startsWith(joined) -> START
        startsWordsInOrder(name) -> WORDS
        joined.length > 1 && name.initials.startsWith(joined) -> INITIALS
        words.all { word -> name.words.any { it.startsWith(word) } } -> ANY_ORDER
        joined.length >= minMiddleLength(joined) && joined in name.joined -> MIDDLE
        allowsTypos && hasTypo(name) -> TYPO
        else -> null
    }

    fun rate(name: String) = rate(Name(name))

    /** "go ma" for Google Maps, or "tubemu" for YouTube Music. */
    private fun startsWordsInOrder(name: Name): Boolean {
        var next = 0
        for (word in words) {
            val found = (next until name.words.size).firstOrNull { startsAt(name, it, word) } ?: return false
            next = found + 1
        }
        return true
    }

    private fun startsAt(name: Name, index: Int, word: String): Boolean {
        var rest = word
        for (i in index until name.words.size) {
            val nameWord = name.words[i]
            if (nameWord.startsWith(rest)) return true
            if (!rest.startsWith(nameWord)) return false
            rest = rest.substring(nameWord.length)
        }
        return false
    }

    private fun hasTypo(name: Name): Boolean {
        val allowed = when {
            joined.length < 4 -> return false
            joined.length < 8 -> 1
            else -> 2
        }
        // The first letter is rarely wrong, and most names that differ there are other names
        return name.words.indices.any { index ->
            name.words[index].first() == joined.first() &&
                startsWithTypos(name.words.subList(index, name.words.size).joinToString("").take(joined.length + allowed), allowed)
        }
    }

    /** If the start of [text] turns into the query with at most [allowed] changes. */
    private fun startsWithTypos(text: String, allowed: Int): Boolean {
        val query = joined
        var beforePrevious = IntArray(0)
        var previous = IntArray(text.length + 1) { it }
        for (i in 1..query.length) {
            val current = IntArray(text.length + 1)
            current[0] = i
            for (j in 1..text.length) {
                val isSame = query[i - 1] == text[j - 1]
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + if (isSame) 0 else 1)
                // Two letters the wrong way round
                if (i > 1 && j > 1 && query[i - 1] == text[j - 2] && query[i - 2] == text[j - 1]) {
                    current[j] = minOf(current[j], beforePrevious[j - 2] + 1)
                }
            }
            beforePrevious = previous
            previous = current
        }
        return previous.min() <= allowed
    }

    companion object {
        const val EXACT = 0
        const val START = 1
        const val WORDS = 2
        const val INITIALS = 3
        const val ANY_ORDER = 4
        const val MIDDLE = 5
        const val TYPO = 6

        private val ACCENTS = Regex("\\p{M}+")

        /** Short texts are in the middle of too many words, but one Chinese character is a word. */
        private fun minMiddleLength(text: String) = if (text.any { Character.isIdeographic(it.code) }) 1 else 3

        fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKD).replace(ACCENTS, "").lowercase(Locale.ROOT)

        /** [atCapitals] also splits names such as WhatsApp and BBCNews. */
        internal fun splitWords(text: String, atCapitals: Boolean = true): List<String> {
            val plain = Normalizer.normalize(text, Normalizer.Form.NFKD).replace(ACCENTS, "")
            val words = mutableListOf<String>()
            val word = StringBuilder()
            fun end() {
                if (word.isNotEmpty()) words += word.toString().lowercase(Locale.ROOT)
                word.clear()
            }
            plain.forEachIndexed { i, char ->
                if (!char.isLetterOrDigit()) {
                    // "Mum's" is one word
                    if (char != '\'' && char != '’') end()
                    return@forEachIndexed
                }
                if (atCapitals && i > 0) {
                    val last = plain[i - 1]
                    val startsWord = char.isUpperCase() && (last.isLowerCase() || last.isDigit() || last.isUpperCase() && plain.getOrNull(i + 1)?.isLowerCase() == true)
                    if (startsWord || char.isLetter() != last.isLetter()) end()
                }
                word.append(char)
            }
            end()
            return words
        }
    }
}
