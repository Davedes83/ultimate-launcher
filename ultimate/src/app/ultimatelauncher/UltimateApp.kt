package app.ultimatelauncher

import android.app.ActivityManager
import android.os.Process
import android.util.Log
import androidx.profileinstaller.ProfileInstaller
import app.ultimatelauncher.backup.Restorer
import app.ultimatelauncher.checkup.StartTimer
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.util.LostWindows
import com.android.launcher3.LauncherApplication
import com.android.launcher3.Utilities
import com.android.launcher3.util.Executors
import java.util.concurrent.Executor

class UltimateApp : LauncherApplication() {
    override fun onCreate() {
        val isMain = isMainProcess()
        if (isMain) StartTimer.onProcessStart()
        // The files of a restored backup have to be there before anything reads them
        if (isMain) Restorer.finish(this)
        RecentsProvider.check(this)
        super.onCreate()
        LostWindows.watch(this)
        if (isMain) Executors.ORDERED_BG_EXECUTOR.handler.postDelayed(::prepareCode, PREPARE_DELAY)
    }

    private fun isMainProcess() = if (Utilities.ATLEAST_P) {
        getProcessName() == packageName
    } else {
        getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty().any { it.pid == Process.myPid() && it.processName == packageName }
    }

    /**
     * Tells Android which code the launcher needs right at the start, so that it's ready the next time. An app store does
     * this when it installs an app, but this one can come as a file. It does nothing after the first time.
     */
    private fun prepareCode() {
        val log = object : ProfileInstaller.DiagnosticsCallback {
            override fun onDiagnosticReceived(code: Int, data: Any?) = Unit

            override fun onResultReceived(code: Int, data: Any?) {
                if (code != ProfileInstaller.RESULT_ALREADY_INSTALLED) Log.i(TAG, "Preparing the code: $code", data as? Throwable)
            }
        }
        try {
            ProfileInstaller.writeProfile(this, Executor(Runnable::run), log)
        } catch (e: RuntimeException) {
            Log.w(TAG, "The code can't be prepared", e)
        }
    }

    private companion object {
        const val TAG = "UltimateApp"

        /** The start itself is more important. */
        const val PREPARE_DELAY = 5_000L
    }
}
