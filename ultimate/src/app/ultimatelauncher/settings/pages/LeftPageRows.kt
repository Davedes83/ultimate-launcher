package app.ultimatelauncher.settings.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.feed.LeftPages
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SwitchRow
import com.android.launcher3.R

/** What a swipe past the first page of the home screen shows. */
@Composable
fun LeftPageRows(s: UltimateSettings) {
    val context = LocalContext.current
    val saved by s.feedProvider.asState()
    val isOn by s.enableFeed.asState()
    val page = LeftPages.getChosen(saved)
    SwitchRow(
        title = stringResource(R.string.left_page_swipe),
        isOn = isOn,
        onChange = s.enableFeed::set,
        summary = remember(page) { getExplanation(LeftPages.isInstalled(context, page), LeftPages.canSlideIn(context, page), page) }
            .let { stringResource(it ?: R.string.left_page_description) },
    )
    if (!isOn) return
    val options = remember {
        listOf(
            Option(LeftPages.GOOGLE) { stringResource(R.string.left_page_google) },
            Option(LeftPages.INFO) { stringResource(R.string.left_page_info) },
        ) + LeftPages.findFeedApps(context).map { app ->
            Option(app.packageName) { app.loadLabel(context.packageManager).toString() }
        }
    }
    ChoiceRow(
        title = stringResource(R.string.left_page_shows),
        value = page,
        options = options,
        onChoose = s.feedProvider::set,
        summary = stringResource(R.string.left_page_shows_description),
    )
}

private fun getExplanation(isInstalled: Boolean, slidesIn: Boolean, page: String): Int? = when {
    !isInstalled -> R.string.left_page_missing
    page == LeftPages.GOOGLE && !slidesIn -> R.string.left_page_google_opens
    page == LeftPages.INFO -> R.string.left_page_info_description
    else -> null
}
