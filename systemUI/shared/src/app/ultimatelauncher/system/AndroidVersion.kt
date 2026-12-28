package app.ultimatelauncher.system

import android.os.Build
import android.os.Build.VERSION_CODES
import androidx.annotation.ChecksSdkIntAtLeast

/** The version of Android on the phone, for the parts that don't know the class with the same names in Launcher3. */
object AndroidVersion {
    @ChecksSdkIntAtLeast(api = VERSION_CODES.R)
    @JvmField
    val ATLEAST_R = Build.VERSION.SDK_INT >= VERSION_CODES.R

    @ChecksSdkIntAtLeast(api = VERSION_CODES.S)
    @JvmField
    val ATLEAST_S = Build.VERSION.SDK_INT >= VERSION_CODES.S

    @ChecksSdkIntAtLeast(api = VERSION_CODES.TIRAMISU)
    @JvmField
    val ATLEAST_T = Build.VERSION.SDK_INT >= VERSION_CODES.TIRAMISU

    @ChecksSdkIntAtLeast(api = VERSION_CODES.UPSIDE_DOWN_CAKE)
    @JvmField
    val ATLEAST_U = Build.VERSION.SDK_INT >= VERSION_CODES.UPSIDE_DOWN_CAKE

    @ChecksSdkIntAtLeast(api = VERSION_CODES.VANILLA_ICE_CREAM)
    @JvmField
    val ATLEAST_V = Build.VERSION.SDK_INT >= VERSION_CODES.VANILLA_ICE_CREAM

    @ChecksSdkIntAtLeast(api = VERSION_CODES.BAKLAVA)
    @JvmField
    val ATLEAST_BAKLAVA = Build.VERSION.SDK_INT >= VERSION_CODES.BAKLAVA

    @ChecksSdkIntAtLeast(api = 37)
    @JvmField
    val ATLEAST_CINNAMON_BUN = Build.VERSION.SDK_INT >= 37
}
