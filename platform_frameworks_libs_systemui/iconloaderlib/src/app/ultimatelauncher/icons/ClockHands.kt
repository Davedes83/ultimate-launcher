package app.ultimatelauncher.icons

/**
 * Which layers of an icon are the hands of a clock, or [NONE], and the time that they show if they aren't turned.
 * Apps and icon packs describe it with the same numbers.
 */
class ClockHands(
    @JvmField val hourLayer: Int = NONE,
    @JvmField val minuteLayer: Int = NONE,
    @JvmField val secondLayer: Int = NONE,
    @JvmField val hour: Int = 0,
    @JvmField val minute: Int = 0,
    @JvmField val second: Int = 0,
) {
    companion object {
        const val NONE = -1
    }
}
