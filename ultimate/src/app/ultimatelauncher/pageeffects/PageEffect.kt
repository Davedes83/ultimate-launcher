package app.ultimatelauncher.pageeffects

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.Option
import com.android.launcher3.R

/** How home screen pages move when you swipe between them. */
enum class PageEffect(@StringRes val labelResId: Int) {
    SLIDE(R.string.page_effect_slide),
    CUBE(R.string.page_effect_cube),
    STACK(R.string.page_effect_stack),
    ZOOM(R.string.page_effect_zoom),
    FADE(R.string.page_effect_fade),
    TILT(R.string.page_effect_tilt),
    FLIP(R.string.page_effect_flip),
    WHEEL(R.string.page_effect_wheel),
    ACCORDION(R.string.page_effect_accordion),
    ;

    companion object {
        /** What pages have to use now. */
        @JvmStatic
        fun getChosen(context: Context) = if (LessMotion.isOn(context)) FADE else UltimateSettings.get(context).homePageEffect.value

        fun fromString(string: String) = entries.firstOrNull { it.name == string } ?: SLIDE

        val options: List<Option<PageEffect>> get() = entries.map {
            Option(it) { stringResource(it.labelResId) }
        }
    }
}
