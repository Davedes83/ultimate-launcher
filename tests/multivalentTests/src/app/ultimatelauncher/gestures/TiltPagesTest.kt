package app.ultimatelauncher.gestures

import android.view.Surface
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TiltPagesTest {

    @Test
    fun angle_getsSmallerWithMoreSensitivity() {
        val angles = listOf(0f, 0.5f, 1f).map(TiltPages::getAngle)
        assertThat(angles).isInOrder(Comparator.reverseOrder<Float>())
        assertThat(TiltPages.getAngle(-1f)).isEqualTo(angles.first())
        assertThat(TiltPages.getAngle(2f)).isEqualTo(angles.last())
    }

    @Test
    fun tilt_followsTheScreen() {
        val change = floatArrayOf(0f, 0.2f, 0.4f)
        assertThat(TiltPages.getTilt(change, Surface.ROTATION_0)).isEqualTo(0.4f)
        assertThat(TiltPages.getTilt(change, Surface.ROTATION_90)).isEqualTo(0.2f)
        assertThat(TiltPages.getTilt(change, Surface.ROTATION_180)).isEqualTo(-0.4f)
        assertThat(TiltPages.getTilt(change, Surface.ROTATION_270)).isEqualTo(-0.2f)
    }
}
