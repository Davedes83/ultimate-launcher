package app.ultimatelauncher.feed

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import app.ultimatelauncher.infopage.InfoPageActivity

/** What a swipe past the first page of the home screen can show. */
object LeftPages {
    const val GOOGLE = "com.google.android.googlequicksearchbox"

    /** The launcher's own page with the time, the battery and so on. */
    const val INFO = "info"

    private const val ACTION_WINDOW = "com.android.launcher3.WINDOW_OVERLAY"

    /** This is only for the launcher that it's preinstalled with, and it passes others on to [GOOGLE]. */
    private const val PIXEL_LAUNCHER = "com.google.android.apps.nexuslauncher"

    /** [saved] is empty as long as the user hasn't chosen anything. */
    fun getChosen(saved: String) = saved.ifEmpty { GOOGLE }

    /** The installed apps, other than Google's, that can draw their page next to the home screen. */
    fun findFeedApps(context: Context): List<ApplicationInfo> = context.packageManager
        .queryIntentServices(Intent(ACTION_WINDOW).setData(Uri.parse("app://${context.packageName}")), 0)
        .map { it.serviceInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != GOOGLE && it.packageName != PIXEL_LAUNCHER }

    /**
     * If the page slides in with the finger. Google's app only does that for launchers that came with
     * the phone, and for debug builds. It opens as an app instead.
     */
    fun canSlideIn(context: Context, page: String): Boolean = when (page) {
        INFO -> false
        GOOGLE -> context.applicationInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_DEBUGGABLE) != 0
        else -> true
    }

    fun isInstalled(context: Context, page: String) = page == INFO || getOpenIntent(context, page) != null || findWindowVersion(context, page) != null

    /** Opens the page as an app, or null if there is none. */
    internal fun getOpenIntent(context: Context, page: String): Intent? = if (page == INFO) Intent(context, InfoPageActivity::class.java) else context.packageManager.getLaunchIntentForPackage(page)

    internal fun getWindowIntent(context: Context, page: String): Intent = Intent(ACTION_WINDOW)
        .setPackage(page)
        .setData(Uri.parse("app://${context.packageName}:${Process.myUid()}?v=7&cv=9"))

    /** The version of the calls that the app understands, or null if it can't draw a window. */
    internal fun findWindowVersion(context: Context, page: String): Int? {
        val service = context.packageManager.resolveService(getWindowIntent(context, page), PackageManager.GET_META_DATA)?.serviceInfo
        return service?.let { it.metaData?.getInt("service.api.version", 1) ?: 1 }
    }
}
