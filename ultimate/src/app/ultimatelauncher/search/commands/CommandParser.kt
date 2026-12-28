package app.ultimatelauncher.search.commands

import app.ultimatelauncher.search.commands.CommandWords.Kind
import java.util.Locale

/** What the user asked for in the search bar. */
sealed interface Command {
    data class Timer(val seconds: Int, val label: String) : Command
    data class Alarm(val hour: Int, val minute: Int, val label: String) : Command
    data object ShowTimers : Command
    data object ShowAlarms : Command

    /** [target] is a number or the name of a contact. */
    data class Call(val target: String) : Command
    data class Text(val target: String) : Command
    data class Navigate(val place: String) : Command
    data class AppInfo(val app: String) : Command
    data class Uninstall(val app: String) : Command
}

/** Reads commands such as "timer 10" or "ruf Mama an". */
object CommandParser {

    private const val MAX_TIMER_SECONDS = 24 * 60 * 60

    /** Chinese, Japanese and Korean signs start here. */
    private const val FIRST_SIGN = '\u2e80'

    private val NUMBER = Regex("""\d{1,5}(?:[.,]\d{1,2})?(?!\d)""")
    private val CLOCK_DURATION = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?(?!\d)""")
    private val CLOCK_TIME = Regex("""(\d{1,2}?)(?:[:.]?(\d{2}))?(?!\d)""")
    private val MINUTES = Regex("""\d{1,2}(?!\d)""")

    /**
     * Returns the command, or nothing if [query] is an ordinary search. An alarm can fit two times
     * of the day: "alarm 7" is offered in the morning and in the evening unless the phone shows 24 hours.
     */
    fun parse(query: String, is24Hour: Boolean, nowMinutes: Int, words: CommandWords): List<Command> {
        val text = TypedText.of(query)
        if (text.plain.isEmpty()) return emptyList()
        return words.patterns.firstNotNullOfOrNull { pattern ->
            pattern.match(text)?.let { create(pattern, it, is24Hour, nowMinutes, words).ifEmpty { null } }
        }.orEmpty()
    }

    private fun create(pattern: CommandWords.Pattern, text: TypedText, is24Hour: Boolean, nowMinutes: Int, words: CommandWords): List<Command> {
        // One letter is still being typed, but one sign can be a whole name in Chinese
        val name = text.original.takeIf { it.length > 1 || it.single() >= FIRST_SIGN }
        return when (pattern.kind) {
            Kind.SHOW_TIMERS -> listOf(Command.ShowTimers)
            Kind.SHOW_ALARMS -> listOf(Command.ShowAlarms)
            Kind.TIMER -> listOfNotNull(parseTimer(Reader(text, words), pattern.needsUnit))
            Kind.ALARM -> parseAlarm(Reader(text, words), is24Hour, nowMinutes)
            Kind.CALL -> listOfNotNull(name?.let(Command::Call))
            Kind.TEXT -> listOfNotNull(name?.let(Command::Text))
            Kind.NAVIGATE -> listOfNotNull(name?.let(Command::Navigate))
            Kind.INFO -> listOf(Command.AppInfo(text.original))
            Kind.UNINSTALL -> listOf(Command.Uninstall(text.original))
        }
    }

    /** "10", "1 h 30", "90 seconds", "1:30" (minutes and seconds) or "1:30:00", and then a name for the timer. */
    private fun parseTimer(reader: Reader, needsUnit: Boolean): Command.Timer? {
        reader.skipSmallWords()
        reader.read(CLOCK_DURATION)?.let { clock ->
            val (first, second, third) = clock.destructured
            val seconds = if (third.isEmpty()) {
                first.toInt() * 60 + second.toInt()
            } else {
                first.toInt() * 3600 + second.toInt() * 60 + third.toInt()
            }
            return createTimer(seconds.toDouble(), reader)
        }

        val words = reader.words
        var seconds = 0.0
        var lastUnit = 0
        while (true) {
            val start = reader.position
            if (reader.read(words.halfWords) != null) {
                val unit = reader.readUnit()
                if (unit == null) {
                    reader.position = start
                    break
                }
                seconds += unit / 2.0
                lastUnit = unit
                continue
            }
            val number = reader.read(NUMBER)?.value?.replace(',', '.')?.toDouble() ?: break
            var unit = reader.readUnit()
            if (unit != null) {
                lastUnit = unit
                if (reader.read(words.halfWords) != null) seconds += unit / 2.0
            } else {
                // "1 h 30" are 30 minutes, and a number alone is always minutes
                unit = if (lastUnit == 0) CommandWords.MINUTE else lastUnit / 60
                if (unit == 0 || reader.isInsideWord() || (needsUnit && lastUnit == 0)) {
                    reader.position = start
                    break
                }
                lastUnit = 1
            }
            seconds += number * unit
            reader.skipAnd()
        }
        return createTimer(seconds, reader)
    }

    private fun createTimer(seconds: Double, reader: Reader): Command.Timer? {
        val rounded = Math.round(seconds).toInt()
        if (rounded !in 1..MAX_TIMER_SECONDS) return null
        return Command.Timer(rounded, reader.readLabel())
    }

    /** "7", "7:30", "730", "7h30", "7 pm", "19 Uhr", "8 de la noche" or "下午3点半", and then a name for the alarm. */
    private fun parseAlarm(reader: Reader, is24Hour: Boolean, nowMinutes: Int): List<Command.Alarm> {
        val words = reader.words
        var part = reader.read(words.dayPartWords)
        reader.skipSmallWords()
        part = part ?: reader.read(words.dayPartWords)
        val isHalfBefore = reader.read(words.halfBeforeWords) != null
        val time = reader.read(CLOCK_TIME) ?: return emptyList()
        var hour = time.groupValues[1].toInt()
        var minute = time.groupValues[2].toIntOrNull()
        val hasHourWord = reader.read(words.hourWords) != null
        if (!hasHourWord && reader.isInsideWord() && part == null && !reader.isBefore(words.dayPartWords)) return emptyList()
        if (minute == null && isHalfBefore) {
            hour = if (hour == 1) 12 else hour - 1
            minute = 30
        } else if (minute == null && hasHourWord) {
            minute = if (reader.read(words.halfWords) != null) 30 else reader.readMinutes()
        }
        part = part ?: reader.read(words.dayPartWords)
        if (hour !in 0..23 || (minute ?: 0) > 59) return emptyList()

        val label = reader.readLabel()
        val dayPart = words.dayParts[part]
        val hours = when {
            dayPart != null -> listOf(dayPart.toHour(hour))

            is24Hour || hour !in 1..12 -> listOf(hour)

            // The next one comes first
            else -> listOf(hour % 12, hour % 12 + 12).sortedBy { (it * 60 + (minute ?: 0) - nowMinutes + 24 * 60 - 1) % (24 * 60) }
        }
        return hours.map { Command.Alarm(it, minute ?: 0, label) }
    }

    /** Goes through a text from the start, one word or number at a time. */
    private class Reader(private val text: TypedText, val words: CommandWords) {
        private val plain = text.plain
        var position = 0

        fun read(regex: Regex): MatchResult? = regex.matchAt(plain, position)?.also { moveTo(it.range.last + 1) }

        /** Reads one of the words, which are sorted by their length. */
        fun read(words: List<String>): String? = find(words)?.also { moveTo(position + it.length) }

        fun isBefore(words: List<String>) = find(words) != null

        private fun find(words: List<String>) = words.firstOrNull { plain.startsWith(it, position) && isWordEnd(it, position + it.length) }

        fun readUnit(): Int? = read(words.unitWords)?.let(words.units::get)

        fun skipSmallWords() {
            while (read(words.smallWords) != null) Unit
        }

        /** The word between "1 hour and 30 minutes". */
        fun skipAnd() {
            val start = position
            if (read(words.andWords) != null && plain.getOrNull(position)?.isDigit() != true) position = start
        }

        /** The minutes after "7 Uhr". One digit can also belong to the name of the alarm. */
        fun readMinutes(): Int? {
            val start = position
            skipAnd()
            val minutes = read(MINUTES)?.value
            val hasWord = minutes != null && read(words.minuteWords) != null
            if (minutes != null && (hasWord || (minutes.length == 2 && !isInsideWord()))) return minutes.toInt()
            position = start
            return null
        }

        fun readLabel(): String {
            read(words.smallWords)
            return text.original.substring(position).trim().replaceFirstChar { it.titlecase(Locale.ROOT) }
        }

        /** "10x" is a name, not a number. */
        fun isInsideWord() = position in 1..<plain.length && plain[position - 1].isDigit() && plain[position].isPartOfWord()

        private fun moveTo(next: Int) {
            position = next
            while (position < plain.length && plain[position] == ' ') position++
        }

        private fun isWordEnd(word: String, end: Int) = end >= plain.length || !plain[end].isPartOfWord() || !word.last().isLetterWithSpaces()

        /** Words in Indian languages also have marks that aren't letters. */
        private fun Char.isPartOfWord() = isLetter() || category in MARKS

        /** Chinese, Japanese and Korean words can be followed by the next word without a space. */
        private fun Char.isLetterWithSpaces() = isPartOfWord() && this < FIRST_SIGN
    }

    private val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK)
}
