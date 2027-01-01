package app.ultimatelauncher.glance

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.util.Log
import com.android.launcher3.Utilities

/** A small symbol before a text. The ones that aren't [colored][isColored] get the color of the text. */
class GlanceSymbol(val icon: Icon, val isColored: Boolean = false)

class GlanceButton(val symbol: GlanceSymbol, val label: String, val tap: GlanceTap)

/**
 * Something that happens right now, for example a song that is playing.
 *
 * @property id stays the same while only the texts change.
 * @property rank see [GlanceRank].
 */
class GlanceCard(
    val id: String,
    val rank: Int,
    val title: String,
    val text: String = "",
    val symbol: GlanceSymbol? = null,
    val tap: GlanceTap? = null,
    val buttons: List<GlanceButton> = emptyList(),
)

/** Which card comes first. The date is the last one, except for things that can wait. */
object GlanceRank {
    const val TIP = 100
    const val FLASHLIGHT = 60
    const val LOW_BATTERY = 50
    const val EVENT = 40
    const val RAIN = 30
    const val MUSIC = 20
    const val BATTERY = 10
    const val DATE = 0

    /** Appointments and rain that are still far away. */
    const val LATER = -5
    const val ALARM = -10
}

/** The weather next to the date. [text] is the temperature. [details] has more for a style with room for it, or is empty. */
class GlanceWeather(val text: String, val details: String, val label: String, val symbol: GlanceSymbol, val tap: GlanceTap?)

/** What a tap does. */
fun interface GlanceTap {
    fun run(context: Context)

    companion object {
        private const val TAG = "GlanceTap"

        fun open(intent: Intent) = GlanceTap { context ->
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No app for $intent", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "Not allowed: $intent", e)
            }
        }

        fun send(intent: PendingIntent) = GlanceTap { context ->
            val options = ActivityOptions.makeBasic()
            if (Utilities.ATLEAST_U) options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            try {
                intent.send(context, 0, null, null, null, null, options.toBundle())
            } catch (e: PendingIntent.CanceledException) {
                Log.w(TAG, "The app took it back", e)
            }
        }
    }
}
