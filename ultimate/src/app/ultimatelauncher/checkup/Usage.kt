package app.ultimatelauncher.checkup

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import androidx.profileinstaller.ProfileVerifier
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the launcher needs from the phone right now. Memory is in bytes. */
class Usage(
    val memory: Long,
    val phoneMemory: Long,
    /** Which part of the time one core of the processor worked for the launcher, from 0 to 1. Null if it's too early to say. */
    val work: Float?,
    val startedAt: Long,
) {
    companion object {
        suspend fun measure(context: Context): Usage = withContext(Dispatchers.IO) {
            val own = Debug.MemoryInfo().also(Debug::getMemoryInfo)
            val phone = ActivityManager.MemoryInfo().also(context.getSystemService(ActivityManager::class.java)::getMemoryInfo)
            val running = (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()).coerceAtLeast(1)
            // The start is a lot of work and would hide what comes after it
            val work = if (running < SHORTEST) null else Process.getElapsedCpuTime().toFloat() / running
            Usage(own.totalPss * 1024L, phone.totalMem, work, System.currentTimeMillis() - running)
        }

        private const val SHORTEST = 10 * 60_000L
    }
}

/** Whether Android has translated the code that the launcher needs most, so that it doesn't have to do it while the launcher runs. */
enum class CodeState {
    READY,

    /** Android does it when the phone charges and isn't used. */
    PLANNED,
    UNKNOWN,
    ;

    companion object {
        suspend fun read(): CodeState = withContext(Dispatchers.IO) {
            val status = try {
                ProfileVerifier.getCompilationStatusAsync().get(WAIT_SECONDS, TimeUnit.SECONDS)
            } catch (_: Exception) {
                return@withContext UNKNOWN
            }
            when {
                status.isCompiledWithProfile -> READY
                status.hasProfileEnqueuedForCompilation() -> PLANNED
                else -> UNKNOWN
            }
        }

        private const val WAIT_SECONDS = 5L
    }
}
