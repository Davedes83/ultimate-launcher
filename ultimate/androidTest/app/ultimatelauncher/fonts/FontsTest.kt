package app.ultimatelauncher.fonts

import android.widget.TextView
import app.ultimatelauncher.context
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** The app drawer makes its views on another thread, while the main thread makes some as well. */
class FontsTest {

    @Test
    fun severalThreadsCanGiveTextsTheirFont() {
        val error = AtomicReference<Throwable>()
        val threads = List(4) {
            thread(isDaemon = true) {
                try {
                    repeat(VIEWS) { Fonts.apply(TextView(context), TextRole.ICON) }
                } catch (e: Throwable) {
                    error.set(e)
                }
            }
        }
        val end = System.currentTimeMillis() + TIMEOUT
        threads.forEach { it.join(maxOf(1, end - System.currentTimeMillis())) }
        assertFalse("It hangs", threads.any { it.isAlive })
        assertNull(error.get())
    }

    private companion object {
        const val VIEWS = 5_000
        const val TIMEOUT = 40_000L // ms
    }
}
