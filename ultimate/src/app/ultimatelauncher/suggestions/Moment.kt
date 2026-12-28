package app.ultimatelauncher.suggestions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.min

/**
 * What goes on around the phone at a [time].
 *
 * @param sound the headphones or the car that the phone plays to, [NO_SOUND], or null if nobody knows.
 * @param hasPower whether the phone charges, or null if nobody knows.
 */
data class Moment(val time: Long, val sound: String? = null, val hasPower: Boolean? = null) {

    companion object {
        const val NO_SOUND = ""

        /** Headphones with a cable don't have a name. */
        const val CABLE = "cable"

        fun now(context: Context) = Moment(System.currentTimeMillis(), findSound(context), hasPower(context))

        private fun findSound(context: Context): String {
            val devices = context.getSystemService(AudioManager::class.java)?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
            devices.firstOrNull { it.type in WIRELESS }?.let { return clean(it.productName).ifEmpty { CABLE } }
            return if (devices.any { it.type in WITH_CABLE }) CABLE else NO_SOUND
        }

        /** The history has one launch in each line, with tabs. */
        private fun clean(name: CharSequence?) = name?.toString().orEmpty().replace(Regex("[\\s\\p{Cntrl}]+"), " ").trim()

        private fun hasPower(context: Context): Boolean {
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
            return battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }

        private val WIRELESS = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_BLE_SPEAKER)
        private val WITH_CABLE = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_AUX_LINE)
    }
}

/** The time of the day and the day of the week. */
class ClockTime(time: Long, calendar: Calendar) {
    val minute: Int
    val day: Int

    init {
        calendar.timeInMillis = time
        minute = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        // The night still belongs to the evening before it
        if (minute < NIGHT_ENDS) calendar.add(Calendar.DAY_OF_YEAR, -1)
        day = calendar.get(Calendar.DAY_OF_WEEK)
    }

    val isWeekend get() = day == Calendar.SATURDAY || day == Calendar.SUNDAY

    /** In minutes. 23:50 is close to 0:10. */
    fun getDistance(other: ClockTime): Int {
        val distance = abs(minute - other.minute)
        return min(distance, DAY - distance)
    }

    companion object {
        private const val DAY = 24 * 60
        private const val NIGHT_ENDS = 4 * 60

        fun createCalendar(): Calendar = Calendar.getInstance(TimeZone.getDefault())
    }
}
