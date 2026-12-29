package app.ultimatelauncher

import com.android.launcher3.BuildConfig

/**
 * Which version of the launcher this is.
 *
 * Google Play only lets some kinds of apps use the accessibility access, all files, contacts and the exact location. The
 * version for it doesn't ask for them, see ultimate/play/AndroidManifest.xml, and leaves out everything that needs them.
 */
object Edition {
    val isPlay = BuildConfig.FLAVOR_channel == "play"
}
