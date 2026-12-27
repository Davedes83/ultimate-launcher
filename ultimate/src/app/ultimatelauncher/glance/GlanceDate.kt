package app.ultimatelauncher.glance

import android.content.Context
import android.icu.text.DateFormat
import android.icu.text.DisplayContext
import android.icu.text.SimpleDateFormat
import androidx.annotation.StringRes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.util.Date
import java.util.Locale

/** The calendars that the date can come from. [key] is how it's saved. */
enum class GlanceCalendar(val key: String, @param:StringRes val label: Int) {
    GREGORIAN("gregorian", R.string.smartspace_calendar_gregorian),
    PERSIAN("persian", R.string.smartspace_calendar_persian),
    LUNAR("lunar", R.string.smartspace_calendar_lunar),
    ;

    /** The language is the one that is usual for the calendar. */
    fun getLocale(): Locale = when (this) {
        GREGORIAN -> Locale.getDefault()
        PERSIAN -> Locale.forLanguageTag("fa-u-ca-persian")
        LUNAR -> Locale.forLanguageTag("zh-u-ca-chinese")
    }

    companion object {
        fun parse(key: String) = entries.firstOrNull { it.key == key } ?: GREGORIAN
    }
}

/** [key] is how it's saved. */
enum class GlanceTimeFormat(val key: String, @param:StringRes val label: Int) {
    SYSTEM("system", R.string.smartspace_time_follow_system),
    TWELVE_HOURS("12_hour_format", R.string.smartspace_time_12_hour_format),
    TWENTY_FOUR_HOURS("24_hour_format", R.string.smartspace_time_24_hour_format),
    ;

    fun has24Hours(context: Context) = when (this) {
        SYSTEM -> android.text.format.DateFormat.is24HourFormat(context)
        TWELVE_HOURS -> false
        TWENTY_FOUR_HOURS -> true
    }

    companion object {
        fun parse(key: String) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** Writes dates and times in the way that the user chose. It's made again when that changes. */
class GlanceDate(private val context: Context, settings: UltimateSettings) {
    private val calendar = settings.smartspaceCalendar.value
    private val locale = calendar.getLocale()
    private val has24Hours = settings.smartspaceTimeFormat.value.has24Hours(context)
    private val hasTime = settings.smartspaceShowTime.value
    private val hasDate = settings.smartspaceShowDate.value || !hasTime
    private val formats = mutableMapOf<String, DateFormat>()

    /** The date, the time or both. */
    fun getTitle(now: Date) = when {
        !hasTime -> getDate(now)
        !hasDate -> getTime(now)
        else -> context.getString(R.string.glance_two_parts, getTime(now), getDate(now))
    }

    /** For example "Sat, Dec 26". */
    fun getDate(date: Date) = format("EEEMMMd", date)

    /** For example "Saturday". */
    fun getDayName(date: Date) = format("EEEE", date)

    /** For example "December". */
    fun getMonth(date: Date) = format("LLLL", date)

    /** Without the sign that some languages have after it. */
    fun getDayNumber(date: Date) = pattern("d", date)

    fun getTime(date: Date) = format(if (has24Hours) "Hm" else "hm", date)

    /** Without "AM" and "PM", for the large clock. */
    fun getShortTime(date: Date) = if (has24Hours) getTime(date) else pattern("h:mm", date)

    private fun format(skeleton: String, date: Date) = formats.getOrPut(skeleton) {
        DateFormat.getInstanceForSkeleton(skeleton, locale).apply { setContext(DisplayContext.CAPITALIZATION_FOR_STANDALONE) }
    }.format(date)

    private fun pattern(pattern: String, date: Date) = formats.getOrPut(pattern) { SimpleDateFormat(pattern, locale) }.format(date)
}
