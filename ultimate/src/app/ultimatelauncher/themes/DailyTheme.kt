package app.ultimatelauncher.themes

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import androidx.annotation.StringRes
import app.ultimatelauncher.findApp
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.ScreenOnTracker
import java.io.IOException
import java.text.DateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where the theme of the day comes from. */
enum class DailySource(@param:StringRes val label: Int) {
    RANDOM(R.string.daily_theme_random),
    READY(R.string.themes_ready),
    OWN(R.string.themes_own),
}

/** Another theme every day. It changes while the screen is off, so nobody has to wait for it. */
object DailyTheme {
    private const val JOB = 1031

    /** Whoever is still awake after midnight keeps the theme of the evening. */
    private const val FIRST_HOUR = 4L
    private const val HOURS_BETWEEN_CHECKS = 3L

    private val scope = MainScope()
    private val changes = Mutex()
    private var isListening = false

    /** Call this when the launcher starts, and after each change of the setting. */
    fun update(context: Context) {
        val app = context.findApp()
        val isOn = UltimateSettings.get(app).dailyTheme.value
        if (isOn && !isListening) {
            isListening = true
            ScreenOnTracker.INSTANCE.get(app).addListener { isScreenOn -> if (!isScreenOn) scope.launch { changeSoon(app) } }
        }
        val scheduler = app.getSystemService(JobScheduler::class.java) ?: return
        if (!isOn) return scheduler.cancel(JOB)
        // For a phone that nobody touches before the morning
        if (scheduler.getPendingJob(JOB) != null) return
        val job = JobInfo.Builder(JOB, ComponentName(app, DailyThemeService::class.java))
        scheduler.schedule(job.setPeriodic(TimeUnit.HOURS.toMillis(HOURS_BETWEEN_CHECKS)).setRequiresDeviceIdle(true).setPersisted(true).build())
    }

    private fun getToday() = LocalDateTime.now().minusHours(FIRST_HOUR).toLocalDate().toString()

    fun isDue(context: Context) = with(UltimateSettings.get(context)) { dailyTheme.value && dailyThemeDay.value != getToday() }

    private fun isScreenOff(context: Context) = context.getSystemService(PowerManager::class.java)?.isInteractive == false

    /** Many people turn the screen on again right away, for example to unlock the phone. */
    private suspend fun changeSoon(context: Context) {
        if (!isDue(context)) return
        delay(TimeUnit.SECONDS.toMillis(5))
        changeIfDue(context)
    }

    internal suspend fun changeIfDue(context: Context) = changes.withLock { if (isDue(context) && isScreenOff(context)) change(context) }

    /** Doesn't wait for the next day. */
    suspend fun changeNow(context: Context): ThemeResult = changes.withLock { change(context) }

    private suspend fun change(context: Context): ThemeResult {
        val s = UltimateSettings.get(context)
        // Also if something goes wrong. Another try after each time the screen turns off would use the battery
        s.dailyThemeDay.set(getToday())
        val kept = s.dailyThemeKept.value
        val theme = choose(context, s) ?: return ThemeResult.DONE
        return ThemeChanger.apply(context, theme, withWallpaper = ThemePart.COLORS !in kept || s.dailyThemeSource.value == DailySource.OWN)
    }

    private suspend fun choose(context: Context, s: UltimateSettings): Theme? = when (s.dailyThemeSource.value) {
        DailySource.RANDOM -> RandomTheme.create(s).toTheme("daily", "", s).forDay(s)

        DailySource.READY -> takeTurns(s, ReadyThemes.get(context).filterNot(ReadyThemes::isStandard))?.forDay(s)

        // The user saved everything as they want it
        DailySource.OWN -> SavedThemes.get(context).run {
            load()
            takeTurns(s, themes.value.orEmpty())
        }
    }

    private fun takeTurns(s: UltimateSettings, themes: List<Theme>): Theme? = if (themes.isEmpty()) null else TakeTurns(s.dailyThemesUsed).next(themes) { it.id }

    /** Sizes and the like depend on the eyes and the hands of the user, so they don't change every day. */
    private fun Theme.forDay(s: UltimateSettings): Theme {
        val always = with(s) { listOf(homeIconSizeFactor, homeIconLabelSizeFactor, workspaceTextColor, homePageEffect, dimWallpaper, showNotificationCount, enableLabelInDock) + listOf(iconPackPackage, useIconPackFrame, themedIconPackPackage, prioritizeThemedIconSource) }
        return copy(look = look.withOnes(Look.now(s), always + s.dailyThemeKept.value.flatMap { it.getSettings(s) }))
    }

    /** Saves how everything looks now, before the first theme of the day replaces it. */
    @Throws(IOException::class)
    suspend fun keepLook(context: Context) {
        val saved = SavedThemes.get(context)
        saved.load()
        val now = Look.now(UltimateSettings.get(context))
        if (saved.themes.value.orEmpty().any { it.look == now }) return
        saved.saveNow(context.getString(R.string.daily_theme_before, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())))
    }
}

/** Android starts this while nobody uses the phone. */
class DailyThemeService : JobService() {

    private val scope = MainScope()

    override fun onStartJob(params: JobParameters): Boolean {
        if (!DailyTheme.isDue(this)) return false
        scope.launch {
            DailyTheme.changeIfDue(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    /** False, because it starts again by itself. */
    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
