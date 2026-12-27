package app.ultimatelauncher.suggestions

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** What the suggestions may go by. */
data class Clues(val time: Boolean = true, val sound: Boolean = true, val power: Boolean = true, val order: Boolean = true)

/**
 * Rates apps by how often they were opened in moments like this one. Every launch counts, but more if it was at the
 * same time of the day, with the same headphones and so on, and less the longer ago it was.
 *
 * @param launches the oldest one is the first.
 */
class Suggester(private val launches: List<Launch>, private val now: Moment, private val clues: Clues = Clues()) {

    class Rated(val app: String, val score: Double, val reason: Reason)

    /** How much each clue speaks for one launch. 1 is neither for nor against it. */
    private class Weights(val base: Double, val time: Double, val day: Double, val sound: Double, val power: Double, val order: Double) {
        val total get() = base * time * day * sound * power * order
    }

    private val calendar = ClockTime.createCalendar()
    private val clock = ClockTime(now.time, calendar)
    private val clocks = launches.map { ClockTime(it.time, calendar) }

    /** The app that was open right before this. */
    private val before = launches.lastOrNull()?.takeIf { now.time - it.time in 0..SESSION_MS }?.app

    private val soundShare = getShare(now.sound) { it.sound }
    private val powerShare = getShare(now.hasPower) { it.hasPower }

    /** The best one is the first. */
    fun rate(): List<Rated> {
        val weights = launches.mapIndexed { index, launch -> weigh(launch, clocks[index], launches.getOrNull(index - 1)) }
        val everything = Average(weights)
        return launches.indices.groupBy { launches[it].app }.map { (app, indices) ->
            val own = indices.map(weights::get)
            var score = own.sumOf { it.total }
            // It was just closed. The recent apps have it anyway
            if (app == before) score *= JUST_CLOSED
            Rated(app, score, findReason(indices, Average(own), everything))
        }.filter { it.score > 0 }.sortedByDescending { it.score }
    }

    private fun weigh(launch: Launch, then: ClockTime, previous: Launch?): Weights {
        val age = max(0L, now.time - launch.time) / DAY_MS
        var base = 0.5.pow(age / HALF_AFTER_DAYS)
        if (launch.isFromAndroid) base *= FROM_ANDROID
        // Someone who looks at an app again and again doesn't need it more
        if (previous?.app == launch.app && launch.time - previous.time < SESSION_MS) base *= AGAIN

        var time = 1.0
        var day = 1.0
        if (clues.time) {
            val distance = clock.getDistance(then) / TIME_WIDTH
            time = OTHER_TIME + (1 - OTHER_TIME) * exp(-distance * distance / 2)
            day = if (then.day == clock.day) {
                1.0
            } else if (then.isWeekend == clock.isWeekend) {
                SIMILAR_DAY
            } else {
                OTHER_DAY
            }
        }
        val sound = if (clues.sound) compare(launch.moment.sound, now.sound, Moment.NO_SOUND, soundShare, MAX_SOUND) else 1.0
        val power = if (clues.power) compare(launch.moment.hasPower, now.hasPower, false, powerShare, MAX_POWER) else 1.0
        val order = if (clues.order && before != null && previous?.app == before && launch.app != before && launch.time - previous.time < SESSION_MS) FOLLOWS else 1.0
        return Weights(base, time, day, sound, power, order)
    }

    /**
     * Something [usual] such as no headphones says little. The less common it is, the more it says: it's a small [share]
     * of all launches, and those would get lost between all others.
     */
    private fun <T> compare(then: T?, now: T?, usual: T, share: Double, most: Double): Double = when {
        then == null || now == null -> 1.0

        then == now -> if (now == usual) 1.0 else min(most, 1 / share)

        // Other headphones
        then != usual && now != usual -> SIMILAR

        else -> UNLIKE
    }

    /** How many of the launches were in a moment like this one. */
    private fun <T> getShare(now: T?, get: (Moment) -> T?): Double {
        val known = launches.mapNotNull { get(it.moment) }
        return (known.count { it == now } + 1.0) / (known.size + 1.0)
    }

    private class Average(weights: List<Weights>) {
        private val sum = weights.sumOf { it.base }.coerceAtLeast(MIN)
        val time = weights.sumOf { it.base * it.time } / sum
        val day = weights.sumOf { it.base * it.day } / sum
        val sound = weights.sumOf { it.base * it.sound } / sum
        val power = weights.sumOf { it.base * it.power } / sum
        val order = weights.sumOf { it.base * it.order } / sum
    }

    /** The clue that speaks more for this app than for all others. It has to be more than a coincidence. */
    private fun findReason(indices: List<Int>, own: Average, all: Average): Reason {
        if (indices.size < MIN_LAUNCHES) return Reason.Often
        fun isEnough(isLike: (Int) -> Boolean) = indices.count(isLike) >= MIN_LAUNCHES
        val candidates = buildList {
            val sound = now.sound
            if (clues.sound && !sound.isNullOrEmpty() && isEnough { launches[it].moment.sound == sound }) add(own.sound / all.sound to Reason.Sound(sound))
            if (clues.power && now.hasPower == true && isEnough { launches[it].moment.hasPower == true }) add(own.power / all.power to Reason.Power)
            if (clues.order && before != null && isEnough { launches.getOrNull(it - 1)?.app == before }) add(own.order / all.order to Reason.After(before))
            if (clues.time) {
                if (isEnough { clock.getDistance(clocks[it]) < TIME_WIDTH }) add(own.time / all.time to Reason.Time)
                if (clock.isWeekend) {
                    if (isEnough { clocks[it].isWeekend }) add(own.day / all.day to Reason.Weekend)
                } else {
                    if (isEnough { clocks[it].day == clock.day }) add(own.day / all.day to Reason.Day(clock.day))
                }
            }
        }
        val (lift, reason) = candidates.maxByOrNull { it.first } ?: return Reason.Often
        return if (lift >= MIN_LIFT) reason else Reason.Often
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60_000.0
        const val HALF_AFTER_DAYS = 10.0

        /** Apps that are opened within this time belong together. */
        const val SESSION_MS = 5 * 60_000L
        const val AGAIN = 0.3
        const val JUST_CLOSED = 0.2
        const val FROM_ANDROID = 0.6

        /** In minutes. */
        const val TIME_WIDTH = 60.0
        const val OTHER_TIME = 0.12
        const val SIMILAR_DAY = 0.75
        const val OTHER_DAY = 0.35

        const val UNLIKE = 0.3
        const val SIMILAR = 2.0
        const val MAX_SOUND = 8.0
        const val MAX_POWER = 3.0
        const val FOLLOWS = 4.0

        const val MIN_LAUNCHES = 3
        const val MIN_LIFT = 1.35
        const val MIN = 1e-9
    }
}
