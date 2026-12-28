package app.ultimatelauncher.infopage

import android.app.ActivityManager
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.text.format.Formatter
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.ultimatelauncher.apps.AppUsage
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.pageeffects.WindowEffect
import app.ultimatelauncher.theme.EdgeToEdge
import app.ultimatelauncher.theme.UltimateTheme
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Shows the time, and a few facts about the phone and the day. All of it is read on the phone. */
class InfoPageActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltimateTheme {
                EdgeToEdge()
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    InfoPage(onSwipeBack = ::finish)
                }
            }
        }
    }

    /** It came like a page of the home screen, so it also goes like one. */
    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(WindowEffect.forHome(this).open, WindowEffect.forPageBefore(this).close)
    }
}

private class UsedApp(val packageName: String, val label: String, val icon: Drawable, val usage: AppUsage)

private class Info(
    val time: String,
    val date: String,
    val nextAlarm: String?,
    val batteryPercent: Int,
    val batteryText: String,
    val freeStorage: Long,
    val totalStorage: Long,
    val freeMemory: Long,
    val totalMemory: Long,
    val hasUsageAccess: Boolean,
    val screenTimeMs: Long,
    val opens: Int,
    val topApps: List<UsedApp>,
)

@Composable
private fun InfoPage(onSwipeBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var info by remember { mutableStateOf<Info?>(null) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                info = withContext(Dispatchers.IO) { loadInfo(context) }
                delay(DateUtils.MINUTE_IN_MILLIS - System.currentTimeMillis() % DateUtils.MINUTE_IN_MILLIS)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .swipeBack(onSwipeBack)
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val current = info ?: return@Column
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
            Text(text = current.time, style = MaterialTheme.typography.displayLarge)
            Text(
                text = current.date,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoCard(
            title = stringResource(R.string.info_page_alarm),
            text = current.nextAlarm ?: stringResource(R.string.info_page_no_alarm),
            onClick = { context.open(Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
        )
        InfoCard(
            title = stringResource(R.string.info_page_battery, current.batteryPercent),
            text = current.batteryText,
            progress = current.batteryPercent / 100f,
            onClick = { context.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
        )
        InfoCard(
            title = stringResource(R.string.info_page_storage),
            text = context.getFreeText(current.freeStorage, current.totalStorage),
            progress = 1 - current.freeStorage.toFloat() / current.totalStorage,
            onClick = { context.open(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) },
        )
        InfoCard(
            title = stringResource(R.string.info_page_memory),
            text = context.getFreeText(current.freeMemory, current.totalMemory),
            progress = 1 - current.freeMemory.toFloat() / current.totalMemory,
        )
        if (current.hasUsageAccess) {
            InfoCard(
                title = stringResource(R.string.info_page_screen_time, formatDuration(context, current.screenTimeMs)),
                text = pluralStringResource(R.plurals.info_page_opens, current.opens, current.opens),
            ) {
                current.topApps.forEach { app -> UsedAppRow(app) }
            }
        } else {
            InfoCard(
                title = stringResource(R.string.info_page_screen_time_off),
                text = stringResource(R.string.info_page_screen_time_off_description),
                onClick = { context.open(UsageAccess.requestIntent(context)) },
            )
        }
    }
}

/** Calls [onSwipe] when the finger moves to the side that the page came from. */
@Composable
private fun Modifier.swipeBack(onSwipe: () -> Unit): Modifier {
    val minDistance = with(LocalDensity.current) { 64.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }
    return draggable(
        state = rememberDraggableState { distance += it },
        orientation = Orientation.Horizontal,
        reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
        onDragStarted = { distance = 0f },
        onDragStopped = { if (distance < -minDistance) onSwipe() },
    )
}

@Composable
private fun InfoCard(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit = {},
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            content()
        }
    }
}

@Composable
private fun UsedAppRow(app: UsedApp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::open) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painter = rememberDrawablePainter(app.icon), contentDescription = null, modifier = Modifier.size(32.dp))
        Text(text = app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(
            text = formatDuration(context, app.usage.timeMs),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun loadInfo(context: Context): Info {
    val now = Date()
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
    val storage = StatFs(Environment.getDataDirectory().path)
    val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val hasUsageAccess = UsageAccess.isGranted(context)
    val usage = AppUsage.getToday(context).filterKeys { it != context.packageName }
    val launchableUsage = usage.filterKeys { context.packageManager.getLaunchIntentForPackage(it) != null }
    return Info(
        time = DateFormat.getTimeFormat(context).format(now),
        date = DateUtils.formatDateTime(context, now.time, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE),
        nextAlarm = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.let {
            DateUtils.formatDateTime(context, it.triggerTime, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_TIME)
        },
        batteryPercent = level * 100 / scale,
        batteryText = getBatteryText(context, battery),
        freeStorage = storage.availableBytes,
        totalStorage = storage.totalBytes,
        freeMemory = memory.availMem,
        totalMemory = memory.totalMem,
        hasUsageAccess = hasUsageAccess,
        screenTimeMs = launchableUsage.values.sumOf { it.timeMs },
        opens = launchableUsage.values.sumOf { it.opens },
        topApps = launchableUsage.entries
            .sortedByDescending { it.value.timeMs }
            .take(TOP_APPS)
            .filter { it.value.timeMs >= DateUtils.MINUTE_IN_MILLIS }
            .mapNotNull { (packageName, appUsage) ->
                runCatching {
                    val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
                    UsedApp(
                        packageName,
                        appInfo.loadLabel(context.packageManager).toString(),
                        appInfo.loadIcon(context.packageManager),
                        appUsage,
                    )
                }.getOrNull()
            },
    )
}

private fun getBatteryText(context: Context, battery: Intent?): String {
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
    val temperature = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
    val state = context.getString(
        when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> R.string.info_page_charging
            BatteryManager.BATTERY_STATUS_FULL -> R.string.info_page_charged
            else -> R.string.info_page_not_charging
        },
    )
    return context.getString(R.string.info_page_battery_details, state, temperature)
}

private fun Context.getFreeText(free: Long, total: Long) = getString(
    R.string.info_page_free,
    Formatter.formatShortFileSize(this, free),
    Formatter.formatShortFileSize(this, total),
)

/** For example "1 h 20 min". */
fun formatDuration(context: Context, timeMs: Long): String {
    val minutes = (timeMs / DateUtils.MINUTE_IN_MILLIS).toInt()
    return if (minutes < 60) {
        context.getString(R.string.duration_minutes, minutes)
    } else {
        context.getString(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    }
}

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w("InfoPage", "Nothing can open $intent", e)
    }
}

private const val TOP_APPS = 5
