package app.ultimatelauncher.gestures

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.PagedView
import com.android.launcher3.Utilities
import kotlin.math.abs

/**
 * Switches pages while an item is moved and the phone is tilted to the side. As long as the phone stays tilted, it goes
 * on to the next page after a pause. What counts is how the phone was held when the item was picked up.
 */
class TiltPages(context: Context, private val pages: PagedView<*>) : SensorEventListener {

    private val settings = UltimateSettings.get(context)
    private val isRtl = Utilities.isRtl(context.resources)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor by lazy {
        sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }

    private val start = FloatArray(9)
    private val now = FloatArray(9)
    private val change = FloatArray(3)
    private var hasStart = false
    private var isWaiting = false
    private var lastSwitch = 0L

    fun start() {
        if (!settings.panToMoveEnabled.value) return
        stop()
        hasStart = false
        isWaiting = false
        sensor?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensors?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(now, event.values)
        if (!hasStart) {
            now.copyInto(start)
            hasStart = true
            return
        }
        SensorManager.getAngleChange(change, now, start)
        val tilt = getTilt(change, pages.display?.rotation ?: return)
        val needed = getAngle(settings.panToMoveSensitivity.value)
        val time = SystemClock.elapsedRealtime()
        if (abs(tilt) < needed) {
            // It has to come back a bit first, because hands aren't still
            if (abs(tilt) < needed * 0.7f) isWaiting = false
            return
        }
        if (isWaiting && time - lastSwitch < PAUSE) return
        isWaiting = true
        lastSwitch = time
        if (tilt > 0 != isRtl) pages.scrollRight() else pages.scrollLeft()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val PAUSE = 900L
        private const val LARGEST_ANGLE = 30f
        private const val SMALLEST_ANGLE = 8f

        /** How far to tilt the phone, in radians. */
        fun getAngle(sensitivity: Float): Float {
            val degrees = LARGEST_ANGLE + (SMALLEST_ANGLE - LARGEST_ANGLE) * sensitivity.coerceIn(0f, 1f)
            return Math.toRadians(degrees.toDouble()).toFloat()
        }

        /**
         * How far the right side of the screen went down, in radians. [change] has the turns around the axes z, x and y
         * of the phone. The one around x has the opposite sign of the others.
         */
        fun getTilt(change: FloatArray, screenRotation: Int): Float = when (screenRotation) {
            Surface.ROTATION_90 -> change[1]
            Surface.ROTATION_180 -> -change[2]
            Surface.ROTATION_270 -> -change[1]
            else -> change[2]
        }
    }
}
