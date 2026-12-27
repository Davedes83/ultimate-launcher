package app.ultimatelauncher.search.commands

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

/** Reads commands such as "timer 10". It doesn't use Android, so it can be tested on a PC. */
object CommandParser {

    private const val MAX_TIMER_SECONDS = 24 * 60 * 60

    private val DURATION_PART = Regex("""(\d{1,5}(?:[.,]\d{1,2})?)\s*(?:(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?!\p{L})|(?![\p{L}\d]))\s*(?:and\s+)?""")
    private val CLOCK_DURATION = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?(?!\d)\s*""")
    private val CLOCK_TIME = Regex("""(\d{1,2})(?:[:.h]?(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?(?![\p{L}\d])\s*""")

    /**
     * Returns the command, or nothing if [query] is an ordinary search. An alarm can fit two times
     * if the user doesn't say am or pm and [is24Hour] is off. The [nowMinutes] after midnight decide
     * which of them comes first.
     */
    fun parse(query: String, is24Hour: Boolean, nowMinutes: Int): List<Command> {
        val text = query.trim().lowercase(Locale.ROOT)
        val word = text.substringBefore(' ')
        // Names and places keep their capitals
        val rest = query.trim().substringAfter(' ', "").trim()
        return when (word) {
            "timer" -> if (rest.isEmpty()) listOf(Command.ShowTimers) else listOfNotNull(parseTimer(rest))

            "alarm" -> if (rest.isEmpty()) listOf(Command.ShowAlarms) else parseAlarm(rest, is24Hour, nowMinutes)

            "wake" -> if (rest.startsWith("me ", ignoreCase = true)) parseAlarm(rest.drop(3).trim().removeWords("up", "at"), is24Hour, nowMinutes) else emptyList()

            "call", "phone", "dial" -> listOfNotNull(Command.Call(rest).takeIf { rest.length > 1 })

            "text", "sms" -> listOfNotNull(Command.Text(rest).takeIf { rest.length > 1 })

            "navigate", "directions" -> rest.removeWords("to").let { place -> listOfNotNull(Command.Navigate(place).takeIf { place.length > 1 }) }

            "info" -> listOfNotNull(Command.AppInfo(rest).takeIf { rest.isNotEmpty() })

            "uninstall" -> listOfNotNull(Command.Uninstall(rest).takeIf { rest.isNotEmpty() })

            else -> when {
                // "10 min timer"
                text.endsWith(" timer") -> listOfNotNull(parseTimer(text.removeSuffix(" timer")))

                else -> emptyList()
            }
        }
    }

    /** "10", "10 min", "1h 30m", "90 seconds eggs" or "5:30". A number alone counts minutes. */
    private fun parseTimer(input: String): Command.Timer? {
        val text = input.removeWords("for").lowercase(Locale.ROOT)
        val clock = CLOCK_DURATION.matchAt(text, 0)
        if (clock != null) {
            val (first, second, third) = clock.destructured
            val seconds = if (third.isEmpty()) {
                first.toInt() * 60 + second.toInt()
            } else {
                first.toInt() * 3600 + second.toInt() * 60 + third.toInt()
            }
            return createTimer(seconds.toDouble(), text.substring(clock.range.last + 1))
        }

        var seconds = 0.0
        var position = 0
        // 0 at the start, or 1 if a smaller unit can't follow
        var lastUnit = 0
        while (position < text.length) {
            val part = DURATION_PART.matchAt(text, position) ?: break
            val number = part.groupValues[1].replace(',', '.').toDouble()
            val unit = when (part.groupValues[2].firstOrNull()) {
                'h' -> 3600

                'm' -> 60

                's' -> 1

                else -> when (lastUnit) {
                    0 -> 60

                    1 -> break

                    // "1h 30"
                    else -> lastUnit / 60
                }
            }
            seconds += number * unit
            lastUnit = if (part.groupValues[2].isEmpty()) 1 else unit
            position = part.range.last + 1
        }
        return createTimer(seconds, text.substring(position))
    }

    private fun createTimer(seconds: Double, label: String): Command.Timer? {
        val rounded = Math.round(seconds).toInt()
        if (rounded !in 1..MAX_TIMER_SECONDS) return null
        return Command.Timer(rounded, label.toLabel())
    }

    /** "7", "7:30", "730", "7pm" or "19:15 gym". */
    private fun parseAlarm(input: String, is24Hour: Boolean, nowMinutes: Int): List<Command.Alarm> {
        val text = input.removeWords("at", "for").lowercase(Locale.ROOT)
        val time = CLOCK_TIME.matchAt(text, 0) ?: return emptyList()
        val hour = time.groupValues[1].toInt()
        val minute = time.groupValues[2].ifEmpty { "0" }.toInt()
        val half = time.groupValues[3].firstOrNull()
        val label = text.substring(time.range.last + 1).toLabel()
        if (hour > 23 || minute > 59 || (half != null && hour !in 1..12)) return emptyList()

        val hours = when {
            half == 'a' -> listOf(hour % 12)
            half == 'p' -> listOf(hour % 12 + 12)
            is24Hour || hour !in 1..12 -> listOf(hour)
            else -> listOf(hour % 12, hour % 12 + 12).sortedBy { (it * 60 + minute - nowMinutes + 24 * 60 - 1) % (24 * 60) }
        }
        return hours.map { Command.Alarm(it, minute, label) }
    }

    private fun String.toLabel() = trim().removeWords("called", "for").replaceFirstChar { it.titlecase(Locale.ROOT) }

    /** Removes each of the [words] from the start, in this order. */
    private fun String.removeWords(vararg words: String) = words.fold(this) { text, word ->
        if (text.startsWith("$word ", ignoreCase = true)) text.drop(word.length + 1).trimStart() else text
    }
}
