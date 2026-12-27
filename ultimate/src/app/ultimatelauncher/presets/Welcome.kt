package app.ultimatelauncher.presets

import android.content.Context
import android.content.Intent
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.Restart
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.util.OnboardingPrefs

/** The setup guide for people who are new to the launcher. It goes on where it was after the launcher had to start again. */
object Welcome {
    enum class Step { HELLO, HOME_SCREEN, PRESET, ACCESS, DONE }

    /** The value of [UltimateSettings.welcomeStep] while the guide isn't in use. */
    const val NOT_OPEN = -1

    /** Whether it was already opened since the launcher started. */
    private var wasOpened = false

    fun getStep(number: Int) = Step.entries.getOrElse(number) { Step.HELLO }

    /** Opens the guide on a new phone, and once more after a restored home screen. */
    fun openIfNeeded(home: HomeActivity) {
        if (wasOpened) return
        val settings = UltimateSettings.get(home)
        val goesOn = settings.welcomeWaits.value
        if (!goesOn && !isNew(home, settings)) return
        settings.welcomeWaits.reset()
        if (!goesOn) begin(home, hasHomeScreen = false)
        wasOpened = true
        home.startActivity(SettingsActivity.createIntent(home, Route.Welcome))
    }

    /** After an update, the user already knows the launcher. */
    private fun isNew(context: Context, settings: UltimateSettings): Boolean {
        if (settings.welcomeWasShown.value || LauncherPrefs.get(context).get(OnboardingPrefs.HOME_BOUNCE_SEEN)) return false
        val app = context.packageManager.getPackageInfo(context.packageName, 0)
        return app.firstInstallTime == app.lastUpdateTime
    }

    /** @param hasHomeScreen if there's already one that the user made. */
    fun begin(context: Context, hasHomeScreen: Boolean) = with(UltimateSettings.get(context)) {
        wasOpened = true
        welcomeWasShown.set(true)
        welcomeKeepsGrid.set(hasHomeScreen)
        welcomeStep.set(Step.HELLO.ordinal)
    }

    fun finish(context: Context) = with(UltimateSettings.get(context)) {
        welcomeStep.reset()
        welcomeKeepsGrid.reset()
    }

    /** Call this before the launcher starts again with the home screen of a backup or of another launcher. */
    fun onRestored(context: Context) = with(UltimateSettings.get(context)) {
        if (welcomeStep.value != Step.HOME_SCREEN.ordinal) return
        welcomeStep.set(Step.PRESET.ordinal)
        welcomeKeepsGrid.set(true)
        welcomeWaits.set(true)
        flush()
    }

    /** The home screen, without the search that a tap on Home opens. */
    fun openHomeScreen(context: Context) = context.startActivity(
        Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(Restart.IS_RESTART, true),
    )
}
