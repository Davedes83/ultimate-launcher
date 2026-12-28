package app.ultimatelauncher.backup

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which automatic backups are deleted after a new one. */
class ScheduledBackupTest {
    private fun file(day: Int, isEmpty: Boolean = false) = ScheduledBackup.SavedFile("backup 2026-12-$day 10.00.00.launcherbackup", Uri.EMPTY, isEmpty)

    private fun findOld(vararg files: ScheduledBackup.SavedFile) = ScheduledBackup.findOld(files.toList().shuffled(), "2026-12-20 10.00.00").map { it.name.substring(15, 17).toInt() }

    @Test
    fun theNewestFiveStay() = assertEquals(listOf(13, 14), findOld(*(13..19).map { file(it) }.toTypedArray()))

    @Test
    fun anEmptyOneNeverTakesThePlaceOfAGoodOne() = assertEquals(listOf(18), findOld(file(15), file(16), file(17), file(18, isEmpty = true), file(19), file(20)))

    /** Some apps for files only know the size later. */
    @Test
    fun theOneFromNowStays() = assertEquals(emptyList<Int>(), findOld(file(19), file(20, isEmpty = true)))
}
