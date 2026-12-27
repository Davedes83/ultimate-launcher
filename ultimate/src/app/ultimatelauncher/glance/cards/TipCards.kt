package app.ultimatelauncher.glance.cards

import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.graphics.drawable.Icon
import androidx.core.content.edit
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.util.OnboardingPrefs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The first steps with the launcher. Each tip is gone once the user has done what it says. */
class TipCards(private val context: Context, settings: UltimateSettings, private val needsSetup: () -> Boolean) : GlanceSource(settings.smartspaceOnboarding, R.string.glance_tips, R.string.smartspace_onboarding_description) {

    private val prefs = LauncherPrefs.getPrefs(context)

    override fun getNews(): Flow<GlanceNews> = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, key -> if (key in KEYS) trySend(GlanceNews(findTip())) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(GlanceNews(findTip()))
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun findTip(): GlanceCard? = when {
        !isDone(HAS_SEEN_DRAWER) -> createTip("swipe", R.string.ultimate_onboarding_welcome, R.string.ultimate_onboarding_swipe_up)
        !isDone(HAS_OPENED_SETTINGS) -> createTip("settings", R.string.ultimate_onboarding_settings, R.string.onboarding_open_settings_subtitle, Route.Start)
        !isDone(HAS_SET_UP_GLANCE) && needsSetup() -> createTip("glance", R.string.smartspace_requires_setup, R.string.glance_tip_setup, Route.AtAGlance)
        else -> null
    }

    private fun isDone(key: String) = prefs.getBoolean(key, false)

    private fun createTip(id: String, title: Int, text: Int, page: Route? = null) = GlanceCard(
        id = "tip-$id",
        rank = GlanceRank.TIP,
        title = context.getString(title),
        text = context.getString(text),
        symbol = GlanceSymbol(Icon.createWithResource(context, R.drawable.ic_lightbulb)),
        tap = page?.let { GlanceTap.open(SettingsActivity.createIntent(context, it)) },
    )

    companion object {
        private val HAS_SEEN_DRAWER = OnboardingPrefs.HOME_BOUNCE_SEEN.sharedPrefKey
        private const val HAS_OPENED_SETTINGS = "pref_hasOpenedSettings"
        private const val HAS_SET_UP_GLANCE = "has_set_up_glance"
        private val KEYS = setOf(HAS_SEEN_DRAWER, HAS_OPENED_SETTINGS, HAS_SET_UP_GLANCE)

        /** Any screen of the settings counts. */
        fun onSettingsOpened(context: Context) = LauncherPrefs.getPrefs(context).edit { putBoolean(HAS_OPENED_SETTINGS, true) }

        fun onGlanceSettingsOpened(context: Context) = LauncherPrefs.getPrefs(context).edit { putBoolean(HAS_SET_UP_GLANCE, true) }
    }
}
