package app.ultimatelauncher.suggestions

import android.content.Context
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import java.text.DateFormatSymbols

/** An app that the user may need now, and why. */
data class Suggestion(val app: ComponentKey, val reason: Reason)

/** What speaks most for an app. */
sealed interface Reason {
    data object Often : Reason

    data object Time : Reason

    /** The [day] is one of [java.util.Calendar]. */
    data class Day(val day: Int) : Reason

    data object Weekend : Reason

    data class Sound(val name: String) : Reason

    data object Power : Reason

    /** The user opens it after this app. */
    data class After(val app: String) : Reason

    data object New : Reason

    /** Nobody knows anything about it yet. */
    data object Unknown : Reason

    /** The [getName] of an app. */
    fun describe(context: Context, getName: (String) -> String?): String? = when (this) {
        Often -> context.getString(R.string.suggestion_often)
        Time -> context.getString(R.string.suggestion_time)
        is Day -> context.getString(R.string.suggestion_day, DateFormatSymbols.getInstance(context.resources.configuration.locales[0]).weekdays[day])
        Weekend -> context.getString(R.string.suggestion_weekend)
        is Sound -> describeSound(context, name)
        Power -> context.getString(R.string.suggestion_power)
        is After -> getName(app)?.let { context.getString(R.string.suggestion_after, it) }
        New -> context.getString(R.string.suggestion_new)
        Unknown -> null
    }

    companion object {
        fun describeSound(context: Context, name: String): String = if (name == Moment.CABLE) context.getString(R.string.suggestion_headphones) else context.getString(R.string.suggestion_sound, name)
    }
}
