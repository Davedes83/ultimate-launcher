package app.ultimatelauncher.modes

import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** One of several home screens, with its own icons, widgets, folders and dock. */
@Serializable
data class LayoutMode(
    val id: Int,
    val name: String,
    val hasWallpaper: Boolean = false,
    val time: TimeTrigger? = null,
    val bluetooth: BluetoothTrigger? = null,
    val wifiName: String? = null,
    val pausesWork: Boolean = false,
    /** The order of its pages, and which of them is the home page. Only up to date while it isn't in use. */
    val pageOrder: String = "",
    val homePage: Int = 0,
) {
    val isAutomatic get() = time != null || bluetooth != null || wifiName != null
}

/** From [start] to [end], in minutes after midnight. The [days] are 1 (Monday) to 7 and count for the start. */
@Serializable
data class TimeTrigger(
    val start: Int = 9 * 60,
    val end: Int = 17 * 60,
    val days: Set<Int> = ALL_DAYS,
) {
    fun isActive(now: LocalDateTime): Boolean {
        val minute = now.hour * 60 + now.minute
        val today = now.dayOfWeek.value
        if (start == end) return today in days
        if (start < end) return today in days && minute in start until end
        // It ends on the next day
        val yesterday = if (today == 1) 7 else today - 1
        return (today in days && minute >= start) || (yesterday in days && minute < end)
    }

    companion object {
        val ALL_DAYS = (1..7).toSet()
    }
}

/** A car, headphones or another device that plays sound. The address is empty if Android hides it. */
@Serializable
data class BluetoothTrigger(val name: String, val address: String = "")

/** What is saved about all modes. The first mode exists from the start. */
@Serializable
data class ModesState(
    val modes: List<LayoutMode> = emptyList(),
    val currentId: Int = 0,
    /** The mode whose time, device or network fits now, or 0. It isn't chosen again until that changes. */
    val triggeredId: Int = 0,
    /** Where to go back to when nothing fits any more. */
    val returnId: Int = 0,
) {
    val current get() = modes.firstOrNull { it.id == currentId }
}
