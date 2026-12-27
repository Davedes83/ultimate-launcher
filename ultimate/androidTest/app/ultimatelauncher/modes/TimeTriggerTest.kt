package app.ultimatelauncher.modes

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** When a mode starts and ends by itself. */
class TimeTriggerTest {
    /** 2026-12-28 is a Monday. */
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 27, hour, minute).plusDays(day.toLong())

    @Test
    fun duringTheDay() {
        val work = TimeTrigger(start = 9 * 60, end = 17 * 60, days = setOf(1, 2, 3, 4, 5))
        assertEquals(false, work.isActive(at(1, 8, 59)))
        assertEquals(true, work.isActive(at(1, 9)))
        assertEquals(true, work.isActive(at(5, 16, 59)))
        assertEquals(false, work.isActive(at(5, 17)))
        assertEquals(false, work.isActive(at(6, 12)))
    }

    @Test
    fun overMidnightItBelongsToTheDayWhenItStarted() {
        val night = TimeTrigger(start = 22 * 60, end = 6 * 60, days = setOf(5))
        assertEquals(false, night.isActive(at(5, 5)))
        assertEquals(true, night.isActive(at(5, 23)))
        assertEquals(true, night.isActive(at(6, 5, 59)))
        assertEquals(false, night.isActive(at(6, 6)))
        assertEquals(false, night.isActive(at(6, 23)))
        // From Sunday to Monday
        assertEquals(true, TimeTrigger(start = 22 * 60, end = 6 * 60, days = setOf(7)).isActive(at(1, 3)))
    }

    @Test
    fun theSameStartAndEndIsTheWholeDay() {
        val sunday = TimeTrigger(start = 60, end = 60, days = setOf(7))
        assertEquals(true, sunday.isActive(at(7, 0)))
        assertEquals(true, sunday.isActive(at(7, 23, 59)))
        assertEquals(false, sunday.isActive(at(1, 0)))
    }
}
