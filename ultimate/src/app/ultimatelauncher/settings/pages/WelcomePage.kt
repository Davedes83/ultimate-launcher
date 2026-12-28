package app.ultimatelauncher.settings.pages

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.presets.PresetPart
import app.ultimatelauncher.presets.Presets
import app.ultimatelauncher.presets.Welcome
import app.ultimatelauncher.presets.Welcome.Step
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Badge
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Symbol
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ui.rememberUsageAccess
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.themes.ThemeResult
import app.ultimatelauncher.util.Phone
import com.android.launcher3.R
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Leads somebody who is new through the first steps: a home screen, a [preset][Presets], and what Android has to allow. */
@Composable
fun WelcomePage() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val s = ultimateSettings()
    val scope = rememberCoroutineScope()
    val step = Welcome.getStep(s.welcomeStep.asState().value)
    val pager = rememberPagerState { Presets.all.size }
    var isWorking by remember { mutableStateOf(false) }

    fun goTo(next: Step) = s.welcomeStep.set(next.ordinal)

    fun finish() {
        Welcome.finish(context)
        Welcome.openHomeScreen(context)
        activity?.finish()
    }

    fun usePreset() {
        isWorking = true
        scope.launch {
            // New colors start this screen again meanwhile
            withContext(NonCancellable) {
                val parts = PresetPart.entries.toSet()
                val result = Presets.use(context, Presets.all[pager.currentPage], if (s.welcomeKeepsGrid.value) parts - PresetPart.GRID else parts)
                if (result != ThemeResult.DONE) context.applicationContext.tell(result.text)
                goTo(Step.ACCESS)
            }
            isWorking = false
        }
    }

    BackHandler(isWorking || step != Step.HELLO) { if (!isWorking) goTo(Step.entries[step.ordinal - 1]) }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Top(step, isEnabled = !isWorking, onSkip = ::finish)
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f).widthIn(max = MAX_WIDTH),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                slideInHorizontally(tween(300)) { it / 6 * direction } + fadeIn(tween(220, 80)) togetherWith fadeOut(tween(80))
            },
            label = "step",
        ) { shown ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
                when (shown) {
                    Step.HELLO -> Hello()
                    Step.HOME_SCREEN -> HomeScreens()
                    Step.PRESET -> ChoosePreset(pager)
                    Step.ACCESS -> Access()
                    Step.DONE -> Moves()
                }
            }
        }
        Row(Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (step == Step.PRESET) TextButton({ goTo(Step.ACCESS) }, enabled = !isWorking) { Text(text(R.string.welcome_keep)) }
            Button(
                onClick = {
                    when (step) {
                        Step.PRESET -> usePreset()
                        Step.DONE -> finish()
                        else -> goTo(Step.entries[step.ordinal + 1])
                    }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = !isWorking,
            ) {
                if (isWorking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(text(step.button))
            }
        }
    }
}

private val Step.button
    get() = when (this) {
        Step.HELLO -> R.string.welcome_start
        Step.HOME_SCREEN -> R.string.welcome_fresh
        Step.PRESET -> R.string.preset_use
        Step.ACCESS -> R.string.welcome_next
        Step.DONE -> R.string.welcome_finish
    }

private val MAX_WIDTH = 560.dp

/** How far it is, and a way out. */
@Composable
private fun Top(step: Step, isEnabled: Boolean, onSkip: () -> Unit) = Row(
    modifier = Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().height(56.dp).padding(start = 24.dp, end = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val position = text(R.string.welcome_position, step.ordinal + 1, Step.entries.size)
    Row(Modifier.weight(1f).clearAndSetSemantics { contentDescription = position }, Arrangement.spacedBy(6.dp)) {
        Step.entries.forEach {
            val color = if (it <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            Box(Modifier.weight(1f).height(5.dp).background(color, CircleShape))
        }
    }
    if (step != Step.DONE) TextButton(onSkip, enabled = isEnabled) { Text(text(R.string.welcome_skip)) } else Spacer(Modifier.size(16.dp))
}

@Composable
private fun Title(title: String, description: String) = Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
    Text(title, Modifier.semantics { heading() }, MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium)
    Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
}

// The steps

@Composable
private fun ColumnScope.Hello() {
    Box(Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 28.dp).clearAndSetSemantics {}, Alignment.Center) {
        PresetPicture(Presets.all[1], 128.dp, Modifier.offset(x = (-92).dp, y = 14.dp).rotate(-9f), corners = 18)
        PresetPicture(Presets.all[4], 128.dp, Modifier.offset(x = 92.dp, y = 14.dp).rotate(9f), corners = 18)
        PresetPicture(Presets.all[2], 146.dp, corners = 20)
    }
    Column(Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 32.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Text(text(R.string.welcome_hello, text(R.string.derived_app_name)), Modifier.semantics { heading() }, MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
        Text(text(R.string.welcome_hello_description), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HomeScreens() {
    val chooseBackup = rememberBackupOpener()
    Title(text(R.string.welcome_home), text(R.string.welcome_home_description))
    InstalledLaunchers()
    CardGroup {
        SettingRow(text(R.string.welcome_backup), summary = text(R.string.welcome_backup_description), onClick = chooseBackup)
    }
}

@Composable
private fun ChoosePreset(pager: PagerState) {
    Title(text(R.string.welcome_preset), text(R.string.welcome_preset_description))
    PresetChooser(pager, width = 164.dp)
}

/** What works better with the help of Android. All of it can wait. */
@Composable
private fun Access() {
    val context = LocalContext.current
    Title(text(R.string.welcome_access), text(R.string.welcome_access_description))
    CardGroup(footer = text(R.string.welcome_access_footer)) {
        var isHome by remember { mutableStateOf(Phone.usesThisLauncher(context)) }
        LifecycleResumeEffect(Unit) {
            isHome = Phone.usesThisLauncher(context)
            onPauseOrDispose { }
        }
        val askForHome = rememberLauncherForActivityResult(StartActivityForResult()) { isHome = Phone.usesThisLauncher(context) }
        AccessRow(Symbol(Icons.Rounded.Home, 215f), R.string.welcome_default, R.string.welcome_default_description, isHome) {
            try {
                askForHome.launch(createHomeRequest(context))
            } catch (_: ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        var isAsking by remember { mutableStateOf(false) }
        AccessRow(Symbol(Icons.Rounded.Notifications, 25f), R.string.notification_dots, R.string.welcome_dots_description, canSeeNotifications()) { isAsking = true }
        if (isAsking) NotificationAccessQuestion { isAsking = false }

        AccessRow(Symbol(Icons.Rounded.Timer, 60f), R.string.usage_access_label, R.string.welcome_usage_description, rememberUsageAccess()) { context.startActivity(UsageAccess.requestIntent(context)) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = rememberPermission(Manifest.permission.POST_NOTIFICATIONS)
            AccessRow(Symbol(Icons.Rounded.ReportProblem, 350f), R.string.welcome_reports, R.string.welcome_reports_description, permission.isGranted, permission.ask)
        }
    }
}

/** Android asks right away. Before Android 10, the user has to find the launcher in a list. */
private fun createHomeRequest(context: Context): Intent {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roles = context.getSystemService(RoleManager::class.java)
        if (roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true && !roles.isRoleHeld(RoleManager.ROLE_HOME)) return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }
    return Intent(Settings.ACTION_HOME_SETTINGS)
}

@Composable
private fun AccessRow(symbol: Symbol, title: Int, summary: Int, isAllowed: Boolean, onClick: () -> Unit) = SettingRow(
    title = text(title),
    summary = text(summary),
    start = { Badge(symbol) },
    end = {
        if (isAllowed) {
            Icon(Icons.Rounded.CheckCircle, text(R.string.welcome_allowed), Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
        } else {
            Text(text(R.string.welcome_allow), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    },
    onClick = if (isAllowed) null else onClick,
)

/** What the launcher does with the most important touches. */
@Composable
private fun Moves() {
    Title(text(R.string.welcome_moves), text(R.string.welcome_moves_description))
    CardGroup(footer = text(R.string.welcome_moves_footer)) { MoveRows() }
}
