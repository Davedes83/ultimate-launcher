package app.ultimatelauncher.online

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which versions count as newer than the one on the phone. */
class UpdatesTest {
    private fun check(isNewer: Boolean, version: String, than: String) = assertEquals("$version after $than", isNewer, Updates.isNewer(version, than))

    @Test
    fun aHigherNumberIsNewer() {
        check(true, "1.0.2", "1.0.1")
        check(true, "1.0.10", "1.0.9")
        check(true, "1.1", "1.0.9")
        check(true, "2.0", "1.9.9")
    }

    @Test
    fun theSameOrALowerOneIsNot() {
        check(false, "1.0.1", "1.0.1")
        check(false, "1.0", "1.0.0")
        check(false, "1.0.1", "1.0.2")
        check(false, "0.25.1", "1.0")
    }

    @Test
    fun somethingElseIsNeverNewer() {
        check(false, "", "1.0.1")
        check(false, "2.0-beta", "1.0.1")
        check(false, "latest", "1.0.1")
    }
}
