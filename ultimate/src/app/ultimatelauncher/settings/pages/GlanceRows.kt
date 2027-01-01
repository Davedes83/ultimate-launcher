package app.ultimatelauncher.settings.pages

import android.Manifest.permission.READ_CALENDAR
import android.graphics.Paint
import android.view.ContextThemeWrapper
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.folder.PictureChoice
import app.ultimatelauncher.glance.Glance
import app.ultimatelauncher.glance.GlanceAccess
import app.ultimatelauncher.glance.GlanceRow
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glance.cards.GoogleCards
import app.ultimatelauncher.glance.cards.TipCards
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.hideFromReaders
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.theme.isThemeDark
import app.ultimatelauncher.theme.rowColor
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** What the home screen shows, but with texts that one can read on the page. */
@Composable
internal fun GlancePreview() {
    val context = LocalContext.current
    val themeId = if (isThemeDark()) R.style.AppTheme_Dark else R.style.AppTheme_DarkText
    // As much room as there is on the home screen
    val row = with(LocalDensity.current) { remember { InvariantDeviceProfile.INSTANCE.get(context).getDeviceProfile(context).cellHeightPx }.toDp() }
    CardGroup(title = text(R.string.preview_label)) {
        Surface(Modifier.fillMaxWidth(), color = rowColor()) {
            Box(Modifier.hideFromReaders().padding(8.dp).heightIn(min = PREVIEW_HEIGHT), contentAlignment = Alignment.CenterStart) {
                key(themeId) {
                    AndroidView(
                        factory = {
                            GlanceRow(ContextThemeWrapper(context, themeId)).hideFromReaders().apply {
                                setIsPreview()
                                layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(max = max(PREVIEW_HEIGHT, row)),
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { TipCards.onGlanceSettingsOpened(context) }
}

@Composable
internal fun GlanceStyleChoice() {
    val setting = UltimateSettings.get(LocalContext.current).glanceStyle
    PictureChoice(text(R.string.glance_style), GlanceStyle.entries, setting.asState().value, setting::set, { text(it.label) }) { style, colors -> draw(style, colors) }
}

private fun DrawScope.draw(style: GlanceStyle, colors: List<Color>) {
    val (_, primary, tertiary, secondary) = colors

    // Everything is in relation to the size of the picture
    fun line(start: Float, middle: Float, length: Float, color: Color = secondary) {
        val height = 0.1f
        drawRoundRect(color, Offset(start, middle - height / 2) * size.width, Size(length, height) * size.width, CornerRadius(height / 2 * size.width))
    }

    fun sun(x: Float, y: Float, radius: Float = 0.1f) = drawCircle(tertiary, radius * size.width, Offset(x, y) * size.width)

    fun number(text: String, x: Float, bottom: Float, height: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary.toArgb()
            textSize = height * size.width
            isFakeBoldText = true
        }
        drawContext.canvas.nativeCanvas.drawText(text, x * size.width, bottom * size.width, paint)
    }

    when (style) {
        GlanceStyle.TWO_LINES -> {
            line(0.05f, 0.36f, 0.85f, primary)
            sun(0.15f, 0.63f)
            line(0.32f, 0.63f, 0.35f)
        }

        GlanceStyle.ONE_LINE -> {
            line(0f, 0.5f, 0.45f, primary)
            sun(0.63f, 0.5f)
            line(0.79f, 0.5f, 0.21f)
        }

        GlanceStyle.CLOCK -> {
            number("9:41", 0.02f, 0.58f, 0.48f)
            line(0.05f, 0.76f, 0.7f)
        }

        GlanceStyle.DAY -> {
            number("26", 0f, 0.67f, 0.48f)
            line(0.62f, 0.39f, 0.38f, primary)
            line(0.62f, 0.61f, 0.26f)
        }

        GlanceStyle.WEATHER -> {
            sun(0.17f, 0.5f, 0.17f)
            number("21°", 0.4f, 0.6f, 0.36f)
            line(0.42f, 0.76f, 0.5f)
        }
    }
}

/** The switch for one kind of news. If Android doesn't allow it yet, there's a button for that below it. */
@Composable
internal fun GlanceSourceRow(source: GlanceSource) {
    val glance = Glance.get(LocalContext.current)
    val isOn by source.setting.asState()
    val navigation = LocalNavigation.current
    var hasAccess by remember { mutableStateOf(source.hasAccess()) }
    val update = {
        if (hasAccess != source.hasAccess()) {
            hasAccess = !hasAccess
            glance.onAccessChanged()
        }
    }
    val ask = askForAccess(source, update)
    LifecycleResumeEffect(Unit) {
        update()
        onPauseOrDispose { }
    }
    val label = text(source.label)
    SwitchRow(label, isOn, {
        source.setting.set(it)
        if (it && !hasAccess) ask()
        if (it && source.needsPlace) navigation.navigate(Route.Weather())
    }, summary = text(if (isOn && source.needsPlace) R.string.weather_choose_place else source.description))
    if (isOn && !hasAccess) NoticeRow(text(R.string.glance_access_title), text(getReason(source.access)), text(R.string.glass_access_allow), ask)
}

private fun getReason(access: GlanceAccess) = when (access) {
    GlanceAccess.CALENDAR -> R.string.glance_access_calendar
    GlanceAccess.NOTIFICATIONS -> R.string.glance_access_music
    GlanceAccess.GOOGLE_WIDGET, GlanceAccess.NONE -> R.string.glance_access_google
}

/** Returns what shows the question of Android. */
@Composable
private fun askForAccess(source: GlanceSource, onAnswer: () -> Unit): () -> Unit = when (source.access) {
    GlanceAccess.NONE -> ({})

    GlanceAccess.CALENDAR -> rememberPermission(READ_CALENDAR) { onAnswer() }.ask

    GlanceAccess.NOTIFICATIONS -> {
        var isAsking by remember { mutableStateOf(false) }
        if (isAsking) NotificationAccessQuestion { isAsking = false }
        ({ isAsking = true })
    }

    GlanceAccess.GOOGLE_WIDGET -> {
        val scope = rememberCoroutineScope()
        val activity = LocalActivity.current
        (
            {
                scope.launch {
                    if (activity != null) (source as GoogleCards).askForAccess(activity)
                    onAnswer()
                }
            }
            )
    }
}

private val PREVIEW_HEIGHT = 96.dp
