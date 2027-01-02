package app.ultimatelauncher.themes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat
import app.ultimatelauncher.settings.pages.ThemeSheet
import app.ultimatelauncher.settings.pages.tell
import app.ultimatelauncher.theme.UltimateTheme
import app.ultimatelauncher.themes.effect.ThemeEffect
import com.android.launcher3.R
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Another app opens a theme file with it, or shares one to the launcher. The theme is only in use after a tap on its button. */
class OpenThemeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeEffect.onScreen(window)
        val file = if (intent.action == Intent.ACTION_SEND) IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) else intent.data
        enableEdgeToEdge()
        setContent {
            UltimateTheme { OpenedTheme(file, onDone = ::finish) }
        }
    }
}

@Composable
private fun OpenedTheme(file: Uri?, onDone: () -> Unit) {
    val context = LocalContext.current
    // If Android starts the screen again, the theme is already there
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf<Theme?>(null) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(file) {
        val saved = SavedThemes.get(context)
        val known = id
        opened = if (known == null) {
            context.importTheme(file).also { if (it == null) context.tell(R.string.theme_open_error) }
        } else {
            saved.load()
            saved.themes.value?.firstOrNull { it.id == known }
        }
        id = opened?.id
        if (opened == null) done()
    }
    opened?.let { theme -> ThemeSheet(theme, isOwn = true, onDone) }
}

/** Null if it isn't a theme. */
private suspend fun Context.importTheme(file: Uri?): Theme? = try {
    file?.let { open(it) }?.use { SavedThemes.get(this).import(it) }
} catch (e: IOException) {
    Log.e(TAG, "Can't open the theme", e)
    null
}

/** The other app can answer with any kind of error, and none of them may stop the home screen. */
private suspend fun Context.open(file: Uri): InputStream? = withContext(Dispatchers.IO) {
    try {
        contentResolver.openInputStream(file)
    } catch (e: IOException) {
        Log.e(TAG, "Can't read the file", e)
        null
    } catch (e: RuntimeException) {
        Log.e(TAG, "Can't read the file", e)
        null
    }
}

private const val TAG = "OpenThemeActivity"
