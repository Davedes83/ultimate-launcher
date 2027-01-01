package app.ultimatelauncher.dock.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.gestures.openSearch
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.R

/**
 * A search that the launcher can open directly, so that the user can start to write.
 *
 * @param id how it's saved in the settings.
 * @param logo null for the icon of the app.
 * @param plainLogo a version of the [logo] with one color.
 * @param screen the screen of the app with the search field.
 * @param voiceScreen the screen of the app that listens.
 */
enum class SearchApp(
    val id: String,
    @StringRes val label: Int,
    @DrawableRes val logo: Int?,
    @DrawableRes val plainLogo: Int? = logo,
    val packageName: String? = null,
    private val screen: String? = null,
    private val action: String? = null,
    private val address: String? = null,
    val website: String? = null,
    private val voiceScreen: String? = null,
) {
    LAUNCHER("app_search", R.string.label_search, R.drawable.ic_qsb_search),
    FINDER("samsung_finder", R.string.search_target_finder, null, packageName = "com.samsung.android.app.galaxyfinder"),
    GOOGLE("google", R.string.search_provider_google, R.drawable.ic_super_g_color, packageName = GoogleSearch.PACKAGE, action = "com.google.android.googlequicksearchbox.GOOGLE_SEARCH", website = "https://www.google.com/"),
    GOOGLE_GO("google_go", R.string.search_provider_google_go, R.drawable.ic_super_g_color, packageName = "com.google.android.apps.searchlite", action = GLOBAL_SEARCH),
    YOUTUBE("youtube", R.string.search_provider_youtube, R.drawable.ic_youtube, R.drawable.ic_youtube_tinted, "com.google.android.youtube", action = Intent.ACTION_SEARCH, website = "https://youtube.com/"),
    PIXEL_SEARCH("pixel_search", R.string.search_provider_pixel_search, R.drawable.ic_super_g_color, packageName = "rk.android.app.pixelsearch"),
    SESAME("sesame", R.string.search_provider_sesame, R.drawable.ic_sesame, packageName = "ninja.sesame.app.edge", screen = "ninja.sesame.app.edge.omni.OmniActivity"),
    WIKIPEDIA("wikipedia", R.string.search_provider_wikipedia, R.drawable.ic_wikipedia, packageName = "org.wikipedia", screen = "org.wikipedia.search.SearchActivity", website = "https://wikipedia.org/"),
    GITHUB("github", R.string.search_provider_github, R.drawable.ic_github, website = "https://github.com/search"),
    DUCKDUCKGO("duckduckgo", R.string.search_provider_duckduckgo, R.drawable.ic_duckduckgo, R.drawable.ic_duckduckgo_tinted, "com.duckduckgo.mobile.android", action = "com.duckduckgo.mobile.android.NEW_SEARCH", website = "https://duckduckgo.com/"),
    ECOSIA("ecosia", R.string.search_provider_ecosia, R.drawable.ic_ecosia, packageName = "com.ecosia.android", website = "https://www.ecosia.org/"),
    PRESEARCH("presearch", R.string.search_provider_presearch, R.drawable.ic_presearch, R.drawable.ic_presearch_tinted, "com.presearch", "org.chromium.chrome.browser.TextSearchActivity", website = "https://presearch.com/", voiceScreen = CHROMIUM_VOICE),
    BING("bing", R.string.search_provider_bing, R.drawable.ic_bing, packageName = "com.microsoft.bing", screen = "com.microsoft.clients.bing.autosuggest.AutoSuggestActivity", website = "https://bing.com/", voiceScreen = "com.microsoft.clients.bing.voice.VoiceActivity"),
    BRAVE("brave", R.string.search_provider_brave, R.drawable.ic_brave, R.drawable.ic_brave_tinted, "com.brave.browser", CHROMIUM_WIDGET, website = "https://search.brave.com/"),
    YANDEX("yandex", R.string.search_provider_yandex, R.drawable.ic_yandex, R.drawable.ic_yandex_tinted, "com.yandex.searchapp", "ru.yandex.searchplugin.MainActivity", website = "https://ya.ru/", voiceScreen = "ru.yandex.searchplugin.AssistantActivityAlias"),
    FENNEC("Fennec", R.string.search_provider_fennec, R.drawable.ic_fennec, R.drawable.ic_fennec_tinted, "org.mozilla.fennec_fdroid", FIREFOX_SCREEN, FIREFOX_ACTION),
    FIREFOX("Firefox", R.string.search_provider_firefox, R.drawable.ic_firefox, R.drawable.ic_firefox_tinted, "org.mozilla.firefox", FIREFOX_SCREEN, FIREFOX_ACTION),
    FIREFOX_BETA("FirefoxBeta", R.string.search_provider_firefox_beta, R.drawable.ic_firefox, R.drawable.ic_firefox_tinted, "org.mozilla.firefox_beta", FIREFOX_SCREEN, FIREFOX_ACTION),
    FIREFOX_NIGHTLY("FirefoxNightly", R.string.search_provider_firefox_nightly, R.drawable.ic_firefox, R.drawable.ic_firefox_tinted, "org.mozilla.fenix", FIREFOX_SCREEN, FIREFOX_ACTION),
    ICERAVEN("Iceraven", R.string.search_provider_iceraven, R.drawable.ic_iceraven, R.drawable.ic_iceraven_tinted, "io.github.forkmaintainers.iceraven", FIREFOX_SCREEN, FIREFOX_ACTION),
    STARTPAGE("startpage", R.string.search_provider_startpage, R.drawable.ic_startpage, packageName = "com.startpage.app", screen = CHROMIUM_SEARCH, website = "https://startpage.com/"),
    STARTPAGE_EU("startpage-eu", R.string.search_provider_startpage_eu, R.drawable.ic_startpage, website = "https://eu.startpage.com/"),
    IRONFOX("IronFox", R.string.search_provider_ironfox, R.drawable.ic_ironfox, R.drawable.ic_ironfox_tinted, "org.ironfoxoss.ironfox", FIREFOX_SCREEN, FIREFOX_ACTION),
    WATERFOX("Waterfox", R.string.search_provider_waterfox, R.drawable.ic_waterfox, R.drawable.ic_waterfox_tinted, "net.waterfox.android.release", FIREFOX_SCREEN, FIREFOX_ACTION),
    KAGI("kagi", R.string.search_provider_kagi, R.drawable.ic_kagi, R.drawable.ic_kagi_tinted, "com.kagi.search", "com.kagi.search.HomeActivity", Intent.ACTION_VIEW, "com.kagi.search://widget", "https://kagi.com"),
    CROMITE("cromite", R.string.search_provider_cromite, R.drawable.ic_cromite, R.drawable.ic_cromite_tinted, "org.cromite.cromite", CHROMIUM_SEARCH, Intent.ACTION_WEB_SEARCH),
    VIVALDI("vivaldi", R.string.search_provider_vivaldi, R.drawable.ic_vivaldi, R.drawable.ic_vivaldi_tinted, "com.vivaldi.browser", CHROMIUM_WIDGET, website = "https://vivaldi.com/"),
    ;

    /** Their logo has several colors, and they have a microphone and a camera with the same colors. */
    val isGoogle get() = logo == R.drawable.ic_super_g_color

    /** Whether the app itself can be opened, not only the website. */
    fun hasApp(context: Context) = this == LAUNCHER || findIntent(context) != null

    private fun findIntent(context: Context): Intent? {
        if (packageName == null) return null
        if (this == FINDER) return findFinder(context.packageManager, packageName)
        val intent = Intent(action).addFlags(FLAGS)
        if (address != null) intent.data = Uri.parse(address)
        if (screen != null) intent.setClassName(packageName, screen) else intent.setPackage(packageName)
        val manager = context.packageManager
        return intent.takeIf { manager.resolveActivity(it, 0) != null }
            // The app may have changed its screens. Then at least the app opens
            ?: manager.getLaunchIntentForPackage(packageName)?.addFlags(FLAGS)
    }

    suspend fun open(launcher: HomeActivity, onWebsite: Boolean) {
        if (this == LAUNCHER) return launcher.openSearch()
        if (this == GOOGLE && !onWebsite && GoogleSearch.getInstance(launcher).open(launcher)) return
        val intent = if (onWebsite) null else findIntent(launcher)
        launcher.startActivitySafely(null, intent ?: website?.let(::createWebsiteIntent) ?: return, null)
    }

    private fun createWebsiteIntent(website: String) = Intent(Intent.ACTION_VIEW, Uri.parse(website)).addFlags(FLAGS)

    /** Starts to listen right away. */
    fun findVoiceIntent(context: Context): Intent? {
        val intent = when (this) {
            GOOGLE, PIXEL_SEARCH -> return findGoogleVoice(context.packageManager)
            GOOGLE_GO -> Intent(action).setPackage(packageName).putExtra("openMic", true)
            else -> Intent().setClassName(packageName ?: return null, voiceScreen ?: return null)
        }
        return intent.addFlags(FLAGS).takeIf { context.packageManager.resolveActivity(it, 0) != null }
    }

    /** The Google app still takes the older request, but newer versions close again without showing anything. */
    private fun findGoogleVoice(manager: PackageManager) = listOf(VOICE_ASSIST, Intent.ACTION_VOICE_COMMAND)
        .map { Intent(it).setPackage(GoogleSearch.PACKAGE).addFlags(FLAGS) }
        .firstOrNull { manager.resolveActivity(it, 0) != null }

    /** Their search bars have a button for Google Lens. */
    val usesLens get() = this == GOOGLE || this == PIXEL_SEARCH

    /** Whether the phone has Google Lens, as an app or as a part of the Google app. */
    fun hasLens(context: Context) = usesLens && (findLensIntent(context) != null || GoogleSearch.getInstance(context).hasLens.value)

    /** Opens the camera of Google Lens. */
    suspend fun openLens(launcher: HomeActivity, button: View) {
        val intent = findLensIntent(launcher)
        if (intent != null) {
            launcher.startActivitySafely(button, intent, null)
        } else if (!GoogleSearch.getInstance(launcher).openLens(launcher)) {
            open(launcher, onWebsite = false)
        }
    }

    /** For the separate app. Not all phones have it. */
    private fun findLensIntent(context: Context): Intent? {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName("com.google.ar.lens", "com.google.vr.apps.ornament.app.lens.LensLauncherActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return intent.takeIf { context.packageManager.resolveActivity(it, 0) != null }
    }

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }

        /** Google if the phone has it, like on most phones. */
        fun getDefault(context: Context) = if (GOOGLE.hasApp(context)) GOOGLE else LAUNCHER

        /** Its icon can be hidden, and then it has no normal way to open it. */
        private fun findFinder(manager: PackageManager, packageName: String): Intent? {
            manager.getLaunchIntentForPackage(packageName)?.let { return it.addFlags(FLAGS) }
            val screens = try {
                manager.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES).activities.orEmpty()
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            }
            val main = screens
                .filter { it.exported && it.enabled && it.permission == null }
                .maxByOrNull { screen -> FINDER_WORDS.count { screen.name.substringAfterLast('.').contains(it, ignoreCase = true) } }
            return main?.let { Intent(Intent.ACTION_MAIN).setClassName(packageName, it.name).addFlags(FLAGS) }
        }
    }
}

private const val FLAGS = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
private const val GLOBAL_SEARCH = "android.search.action.GLOBAL_SEARCH"
private const val VOICE_ASSIST = "android.intent.action.VOICE_ASSIST"
private const val CHROMIUM_WIDGET = "org.chromium.chrome.browser.searchwidget.SearchWidgetProviderActivity"
private const val CHROMIUM_SEARCH = "org.chromium.chrome.browser.searchwidget.SearchActivity"
private const val CHROMIUM_VOICE = "org.chromium.chrome.browser.VoiceSearchActivity"
private const val FIREFOX_SCREEN = "org.mozilla.fenix.IntentReceiverActivity"
private const val FIREFOX_ACTION = "org.mozilla.fenix.OPEN_TAB"
private val FINDER_WORDS = listOf("Finder", "Galaxy", "Search", "Main")
