package app.ultimatelauncher.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.android.launcher3.Utilities

/** What the launcher has to know about the phone, because makers change Android and its versions differ. */
object Phone {
    private fun read(name: String) = Utilities.getSystemProperty(name, "").orEmpty()
    private fun hasAny(vararg names: String) = names.any { read(it).isNotEmpty() }
    private fun isBuild(vararg starts: String) = starts.any { it in Build.FINGERPRINT }

    /** Only with the system that OnePlus made, not with another one on its phones. The same goes for the others. */
    @JvmField
    val isOnePlus = hasAny("ro.oxygen.version", "ro.hydrogen.version") || listOf("Oxygen OS", "Hydrogen OS", "O2_BETA", "H2_BETA").any { it in read("ro.rom.version") }

    @JvmField
    val isNothing = hasAny("ro.nothing.version.id", "ro.build.nothing.version", "ro.build.nothing.feature.base")

    private val isSamsung = hasAny("ro.build.version.oneui") || hasAny("ro.build.PDA") && hasAny("ro.build.hidden_ver")

    /** The very first version of Android 15, or its first small update. */
    @JvmField
    val hasEarlyAndroid15 = Utilities.ATLEAST_V && isBuild("AP3A", "AP4A")

    /** The very first version of Android 16. */
    @JvmField
    val hasFirstAndroid16 = isBuild("BP2A.", "BD1A.")

    /** Whether Android asks the launcher where an app should go when it closes. Many makers have their own way. */
    @JvmField
    val asksWhereAppsClose = Utilities.ATLEAST_Q &&
        !isOnePlus &&
        !isSamsung &&
        !hasAny("ro.miui.ui.version.name", "ro.miui.ui.version.code") &&
        !hasAny("ro.build.hw_emui_api_level", "ro.config.huawei_smallwindow") &&
        !hasAny("ro.oppo.version", "ro.build.version.opporom") &&
        !hasAny("ro.meizu.build.number", "ro.meizu.project.id")

    /** Whether the launcher is the one that opens with the Home button. */
    @JvmStatic
    fun usesThisLauncher(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
    }
}
