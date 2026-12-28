package app.ultimatelauncher.search.commands

import android.content.Context
import com.android.launcher3.R
import java.text.Normalizer
import org.json.JSONArray
import org.json.JSONObject

/** The times of a day that people say with an hour, such as "8 in the evening". */
enum class DayPart(val key: String) {
    AM("am"),
    NOON("noon"),
    PM("pm"),
    NIGHT("night"),
    ;

    /** The hour of the day for an hour from 1 to 12. */
    fun toHour(hour: Int) = when {
        hour !in 1..12 -> hour
        this == AM -> hour % 12
        this == PM -> hour % 12 + 12
        this == NOON -> if (hour >= 10) hour else hour + 12
        // 8 at night is in the evening, 12 to 4 is after midnight
        hour == 12 -> 0
        hour < 5 -> hour
        else -> hour + 12
    }
}

/** What the user typed, and the same letters in a [plain] form that is easy to compare. Both have the same length. */
class TypedText private constructor(val original: String, val plain: String) {

    fun part(start: Int, end: Int = plain.length): TypedText {
        var first = start
        var last = end
        while (first < last && plain[first] == ' ') first++
        while (last > first && plain[last - 1] == ' ') last--
        return TypedText(original.substring(first, last), plain.substring(first, last))
    }

    companion object {
        private val SPACES = Regex("[\\s\\u00a0\\u202f\\u3000]+")

        fun of(text: String): TypedText {
            val clean = Normalizer.normalize(text, Normalizer.Form.NFC).replace(SPACES, " ").trim()
            return TypedText(clean, String(CharArray(clean.length) { simplify(clean[it]) }))
        }

        /** Small letters without accents, and the digits and signs of an English keyboard. */
        private fun simplify(char: Char): Char = when {
            char.isDigit() -> '0' + Character.digit(char, 10)
            char in "’‘ʼ`´" -> '\''
            char == '：' -> ':'
            char == '．' -> '.'
            char.lowercaseChar() == 'ё' -> 'е'
            char in '\u00c0'..'\u024f' -> Normalizer.normalize(char.toString(), Normalizer.Form.NFD).first().lowercaseChar()
            else -> char.lowercaseChar()
        }
    }
}

/** The words of the typed commands in some languages, from res/raw/commands.json. */
class CommandWords private constructor(languages: List<JSONObject>) {

    enum class Kind(val key: String) {
        TIMER("timer"),
        SHOW_TIMERS("show_timers"),
        ALARM("alarm"),
        SHOW_ALARMS("show_alarms"),
        CALL("call"),
        TEXT("text"),
        NAVIGATE("navigate"),
        INFO("info"),
        UNINSTALL("uninstall"),
    }

    /** Words around what the user fills in, such as "ruf … an". Without anything to fill in, [end] is null. */
    inner class Pattern(val kind: Kind, val start: String, val end: String?) {
        val length = start.length + (end?.length ?: 0)

        /** "2 timer" are two hours in Norwegian, only "10 min timer" is a timer. */
        val needsUnit get() = start.isEmpty() && end.orEmpty().trim() in units

        fun match(text: TypedText): TypedText? {
            val plain = text.plain
            if (end == null) return text.takeIf { plain == start }
            if (plain.length <= length || !plain.startsWith(start) || !plain.endsWith(end)) return null
            return text.part(start.length, plain.length - end.length).takeIf { it.plain.isNotEmpty() }
        }
    }

    /** Seconds of each unit. If two languages use the same word, the first one wins. */
    val units: Map<String, Int> = buildMap {
        languages.forEach { language ->
            UNITS.forEach { (key, seconds) -> language.getJSONObject("units").words(key).forEach { putIfAbsent(it, seconds) } }
        }
    }
    val hourWords = units.filterValues { it == HOUR }.keys.longestFirst()
    val minuteWords = units.filterValues { it == MINUTE }.keys.longestFirst()
    val unitWords = units.keys.longestFirst()

    val dayParts: Map<String, DayPart> = buildMap {
        languages.forEach { language ->
            DayPart.entries.forEach { part -> language.getJSONObject("units").words(part.key).forEach { putIfAbsent(it, part) } }
        }
    }
    val dayPartWords = dayParts.keys.longestFirst()

    val smallWords = languages.flatMap { it.words("small_words") }.longestFirst()
    val andWords = languages.flatMap { it.words("and") }.longestFirst()

    /** "7点半" is half past seven, "halb 7" is half an hour before it. */
    val halfWords = languages.flatMap { it.words("half") }.longestFirst()
    val halfBeforeWords = languages.flatMap { it.words("half_before") }.longestFirst()

    /** The one with the most fixed words comes first, so "timer auf 10" isn't a timer called "auf 10". */
    val patterns: List<Pattern> = languages.flatMap { language ->
        val hasSpaces = language.optBoolean("spaces", true)
        Kind.entries.flatMap { kind -> language.getJSONObject("commands").words(kind.key).map { createPattern(kind, it, hasSpaces) } }
    }
        // "weck mich um 7" also stands for "weck mich gegen 7", the parser skips the small words
        .flatMap { listOf(it, it.withoutSmallWord()) }
        .distinctBy { Triple(it.kind, it.start, it.end) }
        .sortedByDescending { it.length }

    private fun Pattern.withoutSmallWord(): Pattern {
        if (kind != Kind.TIMER && kind != Kind.ALARM) return this
        val word = smallWords.firstOrNull { start.endsWith(" $it ") } ?: return this
        return Pattern(kind, start.dropLast(word.length + 1), end)
    }

    private fun createPattern(kind: Kind, text: String, hasSpaces: Boolean): Pattern {
        val gap = text.indexOf(GAP)
        if (gap < 0) return Pattern(kind, text, null)
        val start = text.substring(0, gap)
        val end = text.substring(gap + GAP.length)
        return if (hasSpaces) Pattern(kind, start, end) else Pattern(kind, start.trim(), end.trim())
    }

    private fun JSONObject.words(key: String): List<String> {
        val words = optJSONArray(key) ?: JSONArray()
        return List(words.length()) { index ->
            // The spaces beside the gap must stay
            words.getString(index).split(GAP).joinToString(GAP) { part ->
                val plain = TypedText.of(part).plain
                (if (part.startsWith(' ')) " " else "") + plain + (if (part.endsWith(' ')) " " else "")
            }
        }
    }

    private fun Collection<String>.longestFirst() = distinct().sortedByDescending { it.length }

    companion object {
        const val HOUR = 3600
        const val MINUTE = 60
        private const val GAP = "{x}"
        private const val ENGLISH = "en"
        private val UNITS = listOf("hours" to HOUR, "minutes" to MINUTE, "seconds" to 1)

        @Volatile
        private var latest: Pair<List<String>, CommandWords>? = null

        /** The words of all languages the user has chosen on the phone, and the English ones. */
        fun get(context: Context): CommandWords {
            val locales = context.resources.configuration.locales
            return get(context, List(locales.size()) { locales[it].toLanguageTag().substringBefore('-') })
        }

        fun get(context: Context, languages: List<String>): CommandWords {
            latest?.let { (key, words) -> if (key == languages) return words }
            val file = JSONObject(context.resources.openRawResource(R.raw.commands).bufferedReader().use { it.readText() })
            val codes = languages.map { if (it == "no" || it == "nn") "nb" else it } + ENGLISH
            return CommandWords(codes.distinct().mapNotNull(file::optJSONObject)).also { latest = languages to it }
        }
    }
}
