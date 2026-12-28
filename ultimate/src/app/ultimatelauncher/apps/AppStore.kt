package app.ultimatelauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.NameNotFoundException
import androidx.core.net.toUri
import com.android.launcher3.Utilities

/**
 * Where apps come from. The name of an app's package is the end of each link.
 *
 * @property appLink opens the page about an app in the store itself.
 * @property webLink works for everyone, so it can be shared.
 */
enum class AppStore(private val packageName: String, private val appLink: String, private val webLink: String) {
    PLAY("com.android.vending", MARKET, PLAY_WEBSITE),
    AURORA("com.aurora.store", MARKET, PLAY_WEBSITE),
    GALAXY("com.sec.android.app.samsungapps", "samsungapps://ProductDetail/", "https://galaxystore.samsung.com/detail/"),
    F_DROID("org.fdroid.fdroid", F_DROID_WEBSITE, F_DROID_WEBSITE),
    DROID_IFY("com.looker.droidify", F_DROID_WEBSITE, F_DROID_WEBSITE),
    NEO("com.machiav3lli.fdroid", F_DROID_WEBSITE, F_DROID_WEBSITE),
    ;

    fun createLink(app: String) = webLink + app

    /** Falls back to the website if the store doesn't know the link. */
    fun createIntent(context: Context, app: String): Intent {
        val inStore = Intent(Intent.ACTION_VIEW, (appLink + app).toUri()).setPackage(packageName)
        val isKnown = inStore.resolveActivity(context.packageManager) != null
        return (if (isKnown) inStore else Intent(Intent.ACTION_VIEW, createLink(app).toUri())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    companion object {
        /** Returns null for apps that came with the phone or from a file. */
        fun of(context: Context, app: String): AppStore? {
            val store = try {
                if (Utilities.ATLEAST_R) {
                    context.packageManager.getInstallSourceInfo(app).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getInstallerPackageName(app)
                }
            } catch (_: NameNotFoundException) {
                null
            } catch (_: IllegalArgumentException) {
                // Older versions of Android say it like this
                null
            }
            return entries.firstOrNull { it.packageName == store }
        }
    }
}

private const val MARKET = "market://details?id="
private const val PLAY_WEBSITE = "https://play.google.com/store/apps/details?id="
private const val F_DROID_WEBSITE = "https://f-droid.org/packages/"
