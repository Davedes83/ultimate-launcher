package app.ultimatelauncher.modes

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.apps.WorkApps
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.Utilities
import java.time.LocalDateTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Chooses the mode that fits the time, the connected Bluetooth devices or the Wi-Fi network.
 *
 * It only looks while the home screen is visible, so it doesn't use the battery in the background.
 */
class ModeSwitcher(private val launcher: HomeActivity) : DefaultLifecycleObserver {

    private val modes = LayoutModes.getInstance(launcher)
    private var isStarted = false
    private var stateJob: Job? = null
    private var workJob: Job? = null
    private var hasDevices = false
    private var usesWifi = false

    private val audioManager = launcher.getSystemService(AudioManager::class.java)
    private val wifi = WifiName(launcher, ::evaluate)

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = evaluate()
    }

    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(devices: Array<out AudioDeviceInfo>) = evaluate()
        override fun onAudioDevicesRemoved(devices: Array<out AudioDeviceInfo>) = evaluate()
    }

    override fun onStart(owner: LifecycleOwner) {
        // The settings can change while the launcher is open next to them
        stateJob = launcher.lifecycleScope.launch { modes.state.collect { updateListening(true) } }
    }

    override fun onResume(owner: LifecycleOwner) {
        // Android doesn't allow it before
        workJob = launcher.lifecycleScope.launch { modes.state.collect { WorkApps.getInstance(launcher).followMode() } }
    }

    override fun onPause(owner: LifecycleOwner) {
        workJob?.cancel()
    }

    override fun onStop(owner: LifecycleOwner) {
        stateJob?.cancel()
        updateListening(false)
    }

    private fun updateListening(isVisible: Boolean) {
        val all = modes.state.value.modes
        // A mode that was chosen before still has to end if its triggers were removed
        val shouldStart = isVisible && (all.any { it.isAutomatic } || modes.state.value.triggeredId != 0)
        val needsDevices = shouldStart && all.any { it.bluetooth != null }
        val needsWifi = shouldStart && all.any { it.wifiName != null }

        if (shouldStart != isStarted) {
            isStarted = shouldStart
            if (shouldStart) {
                ContextCompat.registerReceiver(
                    launcher,
                    timeReceiver,
                    IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_TIME_CHANGED) },
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
            } else {
                launcher.unregisterReceiver(timeReceiver)
            }
        }
        if (needsDevices != hasDevices) {
            hasDevices = needsDevices
            if (needsDevices) {
                audioManager.registerAudioDeviceCallback(audioCallback, Handler(Looper.getMainLooper()))
            } else {
                audioManager.unregisterAudioDeviceCallback(audioCallback)
            }
        }
        if (needsWifi != usesWifi) {
            usesWifi = needsWifi
            if (needsWifi) wifi.start() else wifi.stop()
        }
        if (shouldStart) evaluate()
    }

    private fun evaluate() {
        if (!isStarted || (usesWifi && !wifi.isKnown)) return
        // Don't take away what the user is doing now. The next minute is soon enough
        val isBusy = !launcher.isInState(LauncherState.NORMAL) ||
            launcher.dragController.isDragging ||
            AbstractFloatingView.getTopOpenView(launcher) != null
        if (isBusy) return
        val state = modes.state.value
        val now = LocalDateTime.now()
        val devices = if (hasDevices) getConnectedDevices(launcher) else emptyList()
        val fitting = state.modes.firstOrNull { mode ->
            mode.time?.isActive(now) == true ||
                mode.bluetooth?.let { wanted -> devices.any { it.isSameDevice(wanted) } } == true ||
                (mode.wifiName != null && mode.wifiName == wifi.name)
        }
        val modeId = fitting?.id ?: 0
        // The launcher can stop while it's switching, and that must not leave it half done
        if (modeId != state.triggeredId) ModesScope.launch { modes.onTriggered(modeId) }
    }

    private fun BluetoothTrigger.isSameDevice(other: BluetoothTrigger) = if (address.isNotEmpty() && other.address.isNotEmpty()) address == other.address else name == other.name

    companion object {

        private val BLUETOOTH_TYPES = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
            if (Utilities.ATLEAST_S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }

        /** The connected devices that play sound. This doesn't need a permission. */
        fun getConnectedDevices(context: Context): List<BluetoothTrigger> = context.getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.type in BLUETOOTH_TYPES }
            .map { device ->
                // Without the permission for nearby devices, Android hides a part of the address
                val address = if (Utilities.ATLEAST_P) device.address.takeIf(BluetoothAdapter::checkBluetoothAddress) else null
                BluetoothTrigger(device.productName.toString(), address.orEmpty())
            }
            .distinctBy { it.name }
    }
}

/** Finds out the name of the Wi-Fi network. This needs access to the location, or [name] is always null. */
class WifiName(context: Context, private val onChange: () -> Unit) {

    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    /** The answer comes a moment after [start]. */
    var isKnown = false
        private set
    var name: String? = null
        private set

    private var callback: ConnectivityManager.NetworkCallback? = null
    private var current: Network? = null
    private val lost = Runnable { update(null, null) }

    fun start() {
        val active = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
        // The launcher can restart while it waits for the network
        val waitingTime = lostAt + RETURN_TIME - SystemClock.elapsedRealtime()
        val hasWifi = active?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        isKnown = !hasWifi && waitingTime <= 0
        if (!hasWifi && !isKnown) handler.postDelayed(lost, waitingTime)
        name = null
        current = null
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        callback = createCallback().also {
            try {
                connectivityManager.registerNetworkCallback(request, it, handler)
            } catch (e: RuntimeException) {
                // There is a limit for each app
                Log.e("WifiName", "Can't follow the network", e)
                isKnown = true
            }
        }
    }

    fun stop() {
        handler.removeCallbacks(lost)
        callback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        callback = null
    }

    private fun createCallback(): ConnectivityManager.NetworkCallback {
        if (!Utilities.ATLEAST_S) return Callback()
        return object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = update(network, capabilities.transportInfo as? WifiInfo)

            override fun onLost(network: Network) = waitForReturn(network)
        }
    }

    @Suppress("DEPRECATION")
    private inner class Callback : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = update(network, wifiManager.connectionInfo)

        override fun onLost(network: Network) = waitForReturn(network)
    }

    /** Phones often lose the network for a few seconds. The home screen shouldn't change each time. */
    private fun waitForReturn(network: Network) {
        // The phone already uses another one
        if (network != current) return
        lostAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(lost)
        handler.postDelayed(lost, RETURN_TIME)
    }

    private fun update(network: Network?, info: WifiInfo?) {
        handler.removeCallbacks(lost)
        current = network
        // Known names are in quotes
        val newName = info?.ssid?.takeIf { it.startsWith('"') }?.trim('"')
        if (isKnown && newName == name) return
        isKnown = true
        name = newName
        onChange()
    }

    private companion object {
        const val RETURN_TIME = 20_000L
        var lostAt = -RETURN_TIME
    }
}
