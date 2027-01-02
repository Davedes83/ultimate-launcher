package app.ultimatelauncher.suggestions

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.UserHandle
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.LaunchCounts
import app.ultimatelauncher.apps.MainApps
import app.ultimatelauncher.apps.ShowableApps
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.glance.listenTo
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The apps that the user may need right now. They are for the dock, the app drawer, the search and the widget.
 * Everything it knows stays on the phone.
 */
class Suggestions private constructor(private val context: Context) {
    private val settings = UltimateSettings.get(context)
    private val history = LaunchHistory(context)

    /** One thing at a time, so nothing else has to be protected. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var signals: Job? = null
    private var waiting: Job? = null
    private var lastRefresh = 0L

    /** Android knows nothing new about the time before this. */
    private var readUntil = 0L

    /** Something changed since the last time. */
    @Volatile
    private var isOutdated = false

    /** Asking Android for each app takes the longest. */
    private val installTimes = HashMap<String, Long>()

    private val saved = SavedSuggestions(context)
    private val current = MutableStateFlow<List<Suggestion>?>(null)

    /** The best one is the first. Null until they are known, and empty if they are off. */
    val now: StateFlow<List<Suggestion>?> = current

    private val clues = with(settings) { listOf(suggestByTime, suggestBySound, suggestByPower, suggestByOrder, suggestionsFromUsage) }

    val isOn get() = settings.enableGlobalPrediction.value && settings.suggestionSource.value == SuggestionSource.OWN

    /** Starts to look for changes. Call this when the apps are loaded. */
    @Synchronized
    fun start() {
        if (signals == null) {
            // The ones from before are better than nothing
            scope.launch { if (current.value.isNullOrEmpty()) current.value = saved.read() }
            signals = scope.launch {
                merge(
                    // While the screen is off, it's enough to know that something changed
                    merge(context.listenTo(Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED), soundChanges()).filter {
                        isScreenOn.also { isOn -> if (!isOn) isOutdated = true }
                    },
                    appChanges().onEach { installTimes.clear() },
                    // They have a value right away
                    clues.map { it.flow.drop(1) }.merge(),
                    settings.neverSuggested.flow.drop(1),
                    settings.hiddenApps.flow.drop(1),
                ).collect { refresh(AFTER_CHANGE) }
            }
        }
        refresh(AFTER_START)
    }

    @Synchronized
    fun stop() {
        signals?.cancel()
        signals = null
        waiting?.cancel()
        waiting = null
        current.value = emptyList()
    }

    /** The user opens the [app] with the launcher. */
    fun onOpened(app: ComponentKey) {
        LaunchCounts.getInstance(context).record(app)
        if (!isOn) return
        scope.launch {
            history.add(Launch(app.toString(), Moment.now(context)))
            // The other app needs the phone's power now
            refresh(AFTER_LAUNCH)
        }
    }

    /** The home screen is back, and maybe much later. */
    fun onReturn() {
        if (isOn && signals != null && (isOutdated || System.currentTimeMillis() - lastRefresh > MAX_AGE.inWholeMilliseconds)) refresh()
    }

    @Synchronized
    fun refresh(wait: Duration = SHORT) {
        waiting?.cancel()
        waiting = scope.launch {
            delay(wait)
            update()
        }
    }

    /** The user doesn't want to see the [app] again, or changed their mind. */
    fun setNever(app: ComponentKey?, isNever: Boolean) {
        val key = app?.toString() ?: return
        with(settings.neverSuggested) { set(if (isNever) value + key else value - key) }
    }

    /** Forgets everything that was learned. */
    fun forget() {
        scope.launch {
            history.forget()
            refresh()
        }
    }

    private suspend fun update() {
        // Without them, the start of the launcher calls this again
        val apps = withTimeoutOrNull(MODEL_WAIT) { getApps() } ?: return
        lastRefresh = System.currentTimeMillis()
        isOutdated = false
        val byKey = apps.associateBy { it.toComponentKey().toString() }
        if (settings.suggestionsFromUsage.value) learnFromAndroid(apps)
        val moment = Moment.now(context)
        val rated = Suggester(history.all, moment, readClues()).rate()
        val never = settings.neverSuggested.value
        val result = LinkedHashMap<String, Reason>()
        fun add(app: String, reason: Reason) {
            if (app in byKey && app !in never) result.putIfAbsent(app, reason)
        }
        fun addAll(apps: List<Suggester.Rated>) = apps.forEach { add(it.app, it.reason) }
        addAll(rated.take(NEW_PLACE))
        findNewApp(apps, history.all)?.let { add(it, Reason.New) }
        addAll(rated.drop(NEW_PLACE))
        // There isn't much to go by in the first days
        if (!history.wasForgotten) {
            LaunchCounts.getInstance(context).getEntries().entries.sortedByDescending { it.value.launchCount }.forEach { add(it.key, Reason.Often) }
        }
        BasicApps.find(context, apps).forEach { add(it, Reason.Unknown) }
        apps.sortedBy { it.title.toString().lowercase() }.forEach { add(it.toComponentKey().toString(), Reason.Unknown) }
        val suggestions = result.map { (app, reason) -> Suggestion(byKey.getValue(app).toComponentKey(), reason) }
        if (suggestions != current.value) {
            current.value = suggestions
            saved.write(suggestions)
        }
        Log.i(TAG, "${suggestions.size} apps from ${history.all.size} launches in ${System.currentTimeMillis() - lastRefresh} ms")
    }

    private val isScreenOn get() = context.getSystemService(PowerManager::class.java)?.isInteractive != false

    private fun readClues() = Clues(
        time = settings.suggestByTime.value,
        sound = settings.suggestBySound.value,
        power = settings.suggestByPower.value,
        order = settings.suggestByOrder.value,
    )

    @WorkerThread
    private fun learnFromAndroid(apps: List<AppInfo>) {
        val now = System.currentTimeMillis()
        val since = maxOf(history.lastFromAndroid + 1, readUntil, now - FROM_ANDROID_MS)
        val main = MainApps(context, apps)
        history.merge(AndroidUsage.read(context, since) { main.find(it)?.toComponentKey()?.toString() })
        // After a "no" for the access, everything has to be read later
        if (UsageAccess.isGranted(context)) readUntil = now
    }

    /** The app that was installed last, if the user hasn't opened it yet. */
    private fun findNewApp(apps: List<AppInfo>, launches: List<Launch>): String? {
        val packages = context.packageManager
        val since = System.currentTimeMillis() - NEW_MS
        val newest = apps.filter { it.user == Process.myUserHandle() }.mapNotNull { app ->
            val name = app.targetPackage ?: return@mapNotNull null
            val time = installTimes.getOrPut(name) { runCatching { packages.getPackageInfo(name, 0).firstInstallTime }.getOrDefault(0L) }
            (app to time).takeIf { time > since }
        }.maxByOrNull { it.second }?.first ?: return null
        val key = newest.toComponentKey().toString()
        return key.takeIf { it !in LaunchCounts.getInstance(context).getEntries() && launches.none { launch -> launch.app == key } }
    }

    /** The apps that may be suggested, from the launcher's own list. */
    private suspend fun getApps(): List<AppInfo> {
        val all = suspendCancellableCoroutine { result ->
            LauncherAppState.getInstance(context).model.enqueueModelUpdateTask { _, _, apps -> result.resume(apps.data.toList()) }
        }
        return ShowableApps.find(context, all)
    }

    private fun soundChanges(): Flow<Unit> = callbackFlow {
        val manager = context.getSystemService(AudioManager::class.java)
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(devices: Array<out AudioDeviceInfo>?) {
                trySend(Unit)
            }

            override fun onAudioDevicesRemoved(devices: Array<out AudioDeviceInfo>?) {
                trySend(Unit)
            }
        }
        manager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { manager?.unregisterAudioDeviceCallback(callback) }
    }

    private fun appChanges(): Flow<Unit> = callbackFlow {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String?, user: UserHandle?) {
                trySend(Unit)
            }

            override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
                trySend(Unit)
            }

            override fun onPackageChanged(packageName: String?, user: UserHandle?) = Unit

            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = Unit

            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = Unit
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { launcherApps.unregisterCallback(callback) }
    }

    companion object {
        private const val TAG = "Suggestions"

        private val SHORT = 300.milliseconds

        /** The launcher itself needs a moment for a new app. */
        private val AFTER_CHANGE = 1.seconds
        private val AFTER_LAUNCH = 2.seconds
        private val AFTER_START = 1.seconds
        private val MODEL_WAIT = 10.seconds
        private val MAX_AGE = 10.minutes
        private const val DAY_MS = 24 * 60 * 60_000L
        private const val FROM_ANDROID_MS = 14 * DAY_MS
        private const val NEW_MS = 2 * DAY_MS

        /** A new app is behind this many others, if there are so many. */
        private const val NEW_PLACE = 2

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: Suggestions? = null

        @JvmStatic
        fun get(context: Context): Suggestions = instance ?: synchronized(this) { instance ?: Suggestions(context.applicationContext).also { instance = it } }
    }
}
