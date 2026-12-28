package app.ultimatelauncher.settings.pages

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import app.ultimatelauncher.settings.ui.RadioRow
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.AppLanguage
import com.android.launcher3.R
import java.util.Locale

/** The language of the launcher. Each one is also written in itself, so that everybody finds the way back. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun languagePage(context: Context) = page(R.string.language_label) {
    group {
        custom(R.string.language_phone) {
            RadioRow(text(R.string.language_phone), AppLanguage.get(context) == null, { AppLanguage.set(context, null) })
        }
        AppLanguage.tags.forEach { tag ->
            custom {
                val name = AppLanguage.getName(tag)
                val translated = Locale.forLanguageTag(tag).displayLanguage
                RadioRow(
                    title = name,
                    isChosen = AppLanguage.get(context) == tag,
                    onChoose = { AppLanguage.set(context, tag) },
                    summary = translated.takeIf { !name.startsWith(it, ignoreCase = true) },
                )
            }
        }
    }
}
