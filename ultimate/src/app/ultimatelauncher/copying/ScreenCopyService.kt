package app.ultimatelauncher.copying

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.pages.makeRestoreRoute
import com.android.launcher3.BuildConfig
import com.android.launcher3.util.DisplayController
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Copies the home screen of another launcher. Launchers only show their layout to apps of the same maker, so it's
 * read from the screen. The user turns the service on for that, and it turns itself off as soon as it's done.
 */
class ScreenCopyService : AccessibilityService() {
    private val scope = MainScope()
    private var banner: CopyBanner? = null

    override fun onServiceConnected() {
        val launcher = ScreenCopy.takeRequest()
        if (launcher == null) {
            // The user found it in the settings of the phone, and has to choose a launcher first
            finish(Route.OtherLauncher)
            return
        }
        val name = ScreenCopy.findLaunchers(this).firstOrNull { it.packageName == launcher }?.name ?: launcher
        val banner = CopyBanner(this, name) { stop(launcher) }.also { it.show() }
        this.banner = banner
        val size = DisplayController.INSTANCE.get(this).info.currentSize
        scope.launch {
            val copier = ScreenCopier(this@ScreenCopyService, launcher, name, Rect(0, 0, size.x, size.y)) { progress -> banner.post { banner.update(progress) } }
            try {
                val copy = copier.copy()
                finish(makeRestoreRoute(Uri.fromFile(write(copy))))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Can't copy $launcher", e)
                copier.report.append("\n${Log.getStackTraceString(e)}")
                ScreenCopy.fail(ScreenCopy.Problem(launcher, wasStopped = false))
                finish(Route.CopyScreen(launcher))
            } finally {
                saveReport(name, copier.report)
            }
        }
    }

    private suspend fun write(copy: CopiedScreen): File = withContext(Dispatchers.IO) {
        ScreenCopy.getCopy(this@ScreenCopyService).also { CopyWriter(this@ScreenCopyService, copy).write(it) }
    }

    private fun saveReport(launcher: String, text: CharSequence) {
        val file = ScreenCopy.getReport(this)
        try {
            file.parentFile?.mkdirs()
            file.writeText("Ultimate Launcher ${BuildConfig.VERSION_DISPLAY_NAME}\n$launcher\nAndroid ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n\n$text")
        } catch (e: IOException) {
            Log.w(TAG, "Can't save the report", e)
        }
    }

    private fun stop(launcher: String) {
        ScreenCopy.fail(ScreenCopy.Problem(launcher, wasStopped = true))
        finish(Route.CopyScreen(launcher))
    }

    /** Opens a page of the settings in the place of the ones where the user turned the service on. */
    private fun finish(route: Route) {
        startActivity(SettingsActivity.createIntent(this, route).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        disableSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        banner?.remove()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {}

    override fun onInterrupt() {}

    private companion object {
        const val TAG = "ScreenCopyService"
    }
}
