package app.ultimatelauncher.search.views

import android.content.Intent
import android.speech.RecognizerIntent
import android.view.View
import android.widget.ImageButton
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.dock.search.GoogleSearch
import app.ultimatelauncher.dock.search.SearchApp
import app.ultimatelauncher.dock.search.SearchBarLook
import app.ultimatelauncher.dock.search.SearchTarget
import app.ultimatelauncher.dock.search.open
import app.ultimatelauncher.gestures.slideUpDrawer
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.ResultActivity
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The logo and the buttons in a search bar of the app drawer. They can be the same as in the dock.
 *
 * @param color for symbols that aren't logos, or null for the one of the theme.
 */
internal class SearchButtons(root: View, private val launcher: HomeActivity, @param:ColorInt private val color: Int? = null, private val openSearch: () -> Unit) {

    private val settings = UltimateSettings.get(launcher)
    private val background = MODEL_EXECUTOR.asCoroutineDispatcher()
    private val icon: ImageButton = root.requireViewById(R.id.search_box_icon)
    private val voice: ImageButton = root.requireViewById(R.id.search_box_voice)
    private val lens: ImageButton = root.requireViewById(R.id.search_box_lens)

    /** The buttons for voice and for the camera, if the user wants them and the phone has them. */
    var extras = emptyList<View>()
        private set

    /** Those with a symbol that may have any color. */
    var symbols = emptyList<ImageButton>()
        private set

    init {
        if (settings.matchHotseatQsbStyle.value) {
            setUpLikeDock()
        } else {
            icon.show(R.drawable.ic_qsb_search, isTinted = true)
            icon.setOnClickListener { openSearch() }
        }
    }

    private fun setUpLikeDock() {
        val target = settings.firstSearchTarget.value
        val app = (target as? SearchTarget.Known)?.app
        val isThemed = settings.themedHotseatQsb.value
        icon.setOnClickListener { launcher.lifecycleScope.launch { target.open(launcher, it) } }
        val logo = if (isThemed) app?.plainLogo else app?.logo
        if (logo != null) {
            icon.show(logo, isTinted = isThemed || app == SearchApp.LAUNCHER)
        } else {
            launcher.lifecycleScope.launch { icon.setImageDrawable(withContext(background) { SearchBarLook.loadAppIcon(launcher, target) }) }
        }
        if (app == null) return
        voice.show(if (app.isGoogle) R.drawable.ic_mic_color else R.drawable.ic_mic_flat, isTinted = isThemed || !app.isGoogle)
        lens.show(R.drawable.ic_lens_color, isTinted = isThemed)
        extras = listOfNotNull(app.findVoiceIntent(launcher)?.let { voice.opens(it) }, lens.takeIf { app.hasLens(launcher) })
        lens.setOnClickListener { launcher.lifecycleScope.launch { app.openLens(launcher, it) } }
        // The dock can be without a search bar
        if (app.usesLens) launcher.lifecycleScope.launch { GoogleSearch.getInstance(launcher).prepare() }
    }

    private fun ImageButton.show(@DrawableRes icon: Int, isTinted: Boolean) {
        setImageDrawable(SearchBarLook.loadIcon(launcher, icon, isTinted, color.takeIf { isTinted }))
        if (isTinted) symbols += this
    }

    private fun View.opens(intent: Intent) = apply { setOnClickListener { launcher.startActivitySafely(it, intent, null) } }

    /** Shows a microphone that gives the search of the launcher what the user says, unless there's one already. */
    fun addSpeech(search: (String) -> Unit) {
        if (extras.isNotEmpty()) return
        launcher.lifecycleScope.launch {
            if (withContext(background) { SPEECH.resolveActivity(launcher.packageManager) } == null) return@launch
            voice.show(R.drawable.ic_mic_flat, isTinted = true)
            voice.setOnClickListener { launcher.lifecycleScope.launch { listen()?.let(search) } }
            voice.isVisible = true
        }
    }

    private suspend fun listen(): String? {
        val result = ResultActivity.open(launcher, SPEECH)
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() } ?: return null
        if (!launcher.isInState(LauncherState.ALL_APPS)) launcher.slideUpDrawer()
        return text
    }

    private companion object {
        val SPEECH: Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
    }
}
