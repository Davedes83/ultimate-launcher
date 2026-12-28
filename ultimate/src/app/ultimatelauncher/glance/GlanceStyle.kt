package app.ultimatelauncher.glance

import androidx.annotation.StringRes
import com.android.launcher3.R

/**
 * What At a Glance looks like. Most styles have a large part that always stays, and next to it or below it the lines
 * that the user can swipe through.
 *
 * @property lines how many of them each card has.
 */
enum class GlanceStyle(@param:StringRes val label: Int, val lines: Int) {
    TWO_LINES(R.string.glance_style_two_lines, 2),
    ONE_LINE(R.string.glance_style_one_line, 1),

    /** The time above the date. */
    CLOCK(R.string.glance_style_clock, 1),

    /** The day of the month, next to its name. */
    DAY(R.string.glance_style_day, 2),

    /** The temperature, next to the date. */
    WEATHER(R.string.glance_style_weather, 2),
}
