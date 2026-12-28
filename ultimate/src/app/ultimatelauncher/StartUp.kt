package app.ultimatelauncher

import android.content.Context
import androidx.annotation.Keep
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.crash.CrashReports
import app.ultimatelauncher.crash.Trouble
import com.android.launcher3.Utilities
import com.android.launcher3.icons.mono.ThemedIconDrawable
import com.android.quickstep.QuickstepProcessInitializer

/** What has to be there before everything else. Launcher3 finds it by the name in config.xml. */
@Keep
class StartUp(context: Context) : QuickstepProcessInitializer(context) {
    override fun init(context: Context) {
        CrashReports.install(context)
        Trouble.install(context)
        ThemedIconDrawable.COLORS_LOADER = { LauncherColors.themedIcon(it, Utilities.isDarkTheme(it)) }
        super.init(context)
    }
}
