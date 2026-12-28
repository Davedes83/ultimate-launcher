package app.ultimatelauncher.drawer

import java.text.Normalizer
import java.util.Locale

/**
 * The list of well-known apps, and of words that say what an app is for. See `app_categories.txt`,
 * which explains how it's written.
 */
class CategoryRules(lines: Sequence<String>) {

    private val packages = HashMap<String, AppCategory>()
    private val words = HashMap<String, AppCategory>()

    init {
        var category: AppCategory? = null
        lines.filterNot { it.startsWith("#") }.forEach { line ->
            AppCategory.fromName(line)?.let {
                category = it
                return@forEach
            }
            val current = category ?: return@forEach
            line.split(' ').filter { it.isNotEmpty() }.forEach {
                if (it.startsWith(WORD)) words[it.substring(1)] = current else packages[it] = current
            }
        }
    }

    /** Looks for the package, then for the part before its last dot, and so on. */
    fun findPackage(packageName: String): AppCategory? {
        var part = packageName
        while (true) {
            packages[part]?.let { return it }
            val end = part.lastIndexOf('.')
            if (end < 0) return null
            part = part.substring(0, end)
        }
    }

    /** Looks for the longest word in the names of the app and its package. Whole words are better than parts. */
    fun findWord(packageName: String, label: CharSequence): AppCategory? {
        var best: AppCategory? = null
        var bestScore = 0
        for (name in split(label.toString()) + split(packageName)) {
            for (start in 0..name.length - MIN_WORD) {
                // Words that are inside of another one say little: it has to be at the start or the end.
                val ends = if (start == 0) MIN_WORD..name.length else name.length..name.length
                for (end in ends) {
                    val length = end - start
                    val isWhole = length == name.length
                    if (!isWhole && length < MIN_PART) continue
                    val score = length + if (isWhole) WHOLE_BONUS else 0
                    if (score <= bestScore) continue
                    best = words[name.substring(start, end)] ?: continue
                    bestScore = score
                }
            }
        }
        return best
    }

    private fun split(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .replace(CAMEL_CASE, " ")
        .lowercase(Locale.ROOT)
        .split(NO_LETTERS)
        .filter { it.length >= MIN_WORD }

    private companion object {
        const val WORD = '~'
        const val MIN_WORD = 2
        const val MIN_PART = 4
        const val WHOLE_BONUS = 3
        val ACCENTS = Regex("\\p{Mn}+")
        val CAMEL_CASE = Regex("(?<=\\p{Ll})(?=\\p{Lu})")
        val NO_LETTERS = Regex("[^\\p{L}\\d]+")
    }
}
