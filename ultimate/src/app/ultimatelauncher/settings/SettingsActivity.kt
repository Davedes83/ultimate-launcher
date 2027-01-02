package app.ultimatelauncher.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import app.ultimatelauncher.dock.search.SearchWidgetPart
import app.ultimatelauncher.glance.cards.TipCards
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.settings.pages.IconTarget
import app.ultimatelauncher.settings.pages.ThemePictures
import app.ultimatelauncher.theme.EdgeToEdge
import app.ultimatelauncher.theme.UltimateTheme
import app.ultimatelauncher.themes.effect.ThemeEffect
import app.ultimatelauncher.widgets.stack.WidgetStacks
import java.io.IOException
import java.util.Base64

/** The settings of the launcher. Other parts of it can also open one of the screens on its own. */
class SettingsActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        ThemePictures.onSettingsVisible()
    }

    override fun onStop() {
        super.onStop()
        ThemePictures.onSettingsHidden()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val start = findStart()
        val setting = intent.getIntExtra(SETTING, 0).takeIf { it != 0 }
        setContent {
            UltimateTheme {
                EdgeToEdge()
                SettingsScreens(start, setting)
            }
        }
        TipCards.onSettingsOpened(this)
    }

    override fun onResume() {
        super.onResume()
        ThemeEffect.onScreen(window)
    }

    private fun findStart(): Route {
        intent.data?.let(Route::fromLink)?.let { return it }
        val text = intent.getStringExtra(ROUTE) ?: return Route.Start
        return try {
            SettingsFile.JSON.decodeFromString<Route>(text).also { it.check() }
        } catch (e: IllegalArgumentException) {
            Log.w("SettingsActivity", "There is no such screen", e)
            Route.Start
        } catch (e: IOException) {
            Log.w("SettingsActivity", "There is no such file", e)
            Route.Start
        }
    }

    /** Any app can open these, also with a text that the screen can't read. */
    private fun Route.check() = when (this) {
        is Route.ChooseIcon -> requireNotNull(IconTarget.parse(app))
        is Route.PackIcons -> requireNotNull(IconTarget.parse(app))
        is Route.Weather -> if (place.isEmpty()) Unit else SettingsFile.JSON.decodeFromString<Place>(place)
        is Route.Restore -> Base64.getUrlDecoder().decode(source)
        is Route.License -> assets.open(asset).close()
        else -> Unit
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        WidgetStacks.getInstance(this).host.onActivityResult(requestCode, resultCode)
        WidgetStacks.forFolders(this).host.onActivityResult(requestCode, resultCode)
        SearchWidgetPart.getHost(this).onActivityResult(requestCode, resultCode)
    }

    companion object {
        private const val ROUTE = "route"
        private const val SETTING = "setting"

        /** Opens the screen [route]. If there is a [setting] with this title, it lights up. */
        @JvmStatic
        @JvmOverloads
        fun createIntent(context: Context, route: Route, @StringRes setting: Int? = null): Intent = Intent(context, SettingsActivity::class.java)
            .putExtra(ROUTE, SettingsFile.JSON.encodeToString(route))
            .apply { if (setting != null) putExtra(SETTING, setting) }
    }
}
