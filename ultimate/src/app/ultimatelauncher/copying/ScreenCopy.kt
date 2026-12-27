package app.ultimatelauncher.copying

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import app.ultimatelauncher.crash.CrashReports
import com.android.launcher3.R
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Another launcher on this phone. */
class InstalledLauncher(val packageName: String, val name: String, val icon: Drawable)

/** Which home screen the user wants to copy, and how it went. The [ScreenCopyService] does it. */
object ScreenCopy {

    /** Why there was nothing to restore from the [launcher]. */
    data class Problem(val launcher: String, val wasStopped: Boolean)

    private val mutableProblem = MutableStateFlow<Problem?>(null)
    val problem: StateFlow<Problem?> = mutableProblem.asStateFlow()

    /** The package of the launcher that is copied as soon as the user turns on the service. */
    private var wanted: String? = null

    fun request(launcher: String) {
        wanted = launcher
        mutableProblem.value = null
    }

    internal fun takeRequest(): String? = wanted.also { wanted = null }

    internal fun fail(problem: Problem) {
        mutableProblem.value = problem
    }

    /** What was copied last, in the same format as the backups of other launchers. */
    internal fun getCopy(context: Context) = File(context.cacheDir, "copied-home-screen.zip")

    fun isCopy(context: Context, source: Uri) = source == Uri.fromFile(getCopy(context))

    /** What the other launcher told about its screen. It stays on the phone until the user shares it. */
    fun getReport(context: Context) = File(context.cacheDir, "logs/home-screen.txt")

    fun createShareIntent(context: Context): Intent = CrashReports.createShareIntent(context, getReport(context), context.getString(R.string.copy_screen_report))

    /** All launchers but this one. */
    fun findLaunchers(context: Context): List<InstalledLauncher> {
        val packages = context.packageManager
        return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            // Android has one that is only there until the phone is unlocked, and it comes after all others
            .filter { it.priority >= 0 && it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { InstalledLauncher(it.activityInfo.packageName, it.loadLabel(packages).toString(), it.loadIcon(packages)) }
            .sortedBy { it.name.lowercase() }
    }
}
