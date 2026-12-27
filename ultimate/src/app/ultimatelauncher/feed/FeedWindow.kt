package app.ultimatelauncher.feed

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.Binder
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Parcelable
import android.os.RemoteException
import android.util.Log

/**
 * A page that another app draws in a window of its own, over the home screen. The launcher tells it
 * how far the finger has moved, and it answers with how much of the page can be seen.
 *
 * The names and numbers of the calls are set by the apps that offer such a page.
 */
internal class FeedWindow(
    private val activity: Activity,
    private val packageName: String,
    private val version: Int,
    private val listener: Listener,
) {
    interface Listener {
        /** If the app is there and lets this launcher show its page. */
        fun onReadyChange(isReady: Boolean)

        /** From 0, the home screen, to 1, the page. */
        fun onProgress(progress: Float)
    }

    private val answers = Answers(this)
    private var remote: IBinder? = null
    private var isAttached = false
    private var isReady = false
    private var activityState = 0

    /** Keeps the app running. It loses the page otherwise. */
    private val lasting = Connection(Context.BIND_AUTO_CREATE or Context.BIND_WAIVE_PRIORITY)

    /** Makes the app as important as the launcher, while that is on the screen. */
    private val visible = Connection(Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT)

    fun open(isStarted: Boolean, isResumed: Boolean, isAttached: Boolean) {
        activityState = (if (isStarted) STARTED else 0) or (if (isResumed) RESUMED else 0)
        this.isAttached = isAttached
        lasting.bind()
        if (isStarted) visible.bind()
    }

    fun close() {
        setAttached(false)
        visible.unbind()
        lasting.unbind()
        answers.window = null
        remote = null
        setReady(false)
    }

    fun setStarted(isStarted: Boolean) {
        if (isStarted) {
            // The app may have been updated in the meantime
            lasting.bind()
            visible.bind()
        } else {
            visible.unbind()
        }
        setActivityState(STARTED, isStarted)
    }

    fun setResumed(isResumed: Boolean) = setActivityState(RESUMED, isResumed)

    private fun setActivityState(flag: Int, isOn: Boolean) {
        activityState = if (isOn) activityState or flag else activityState and flag.inv()
        if (isAttached) sendActivityState()
    }

    private fun sendActivityState() = when {
        version >= 4 -> call(SET_ACTIVITY_STATE) { writeInt(activityState) }
        activityState and RESUMED != 0 -> call(ON_RESUME)
        else -> call(ON_PAUSE)
    }

    /** The page is a child of the launcher's window. */
    fun setAttached(isAttached: Boolean) {
        if (this.isAttached == isAttached) return
        this.isAttached = isAttached
        if (isAttached) attach() else call(WINDOW_DETACHED) { writeInt(if (activity.isChangingConfigurations) 1 else 0) }
    }

    /** The size of the screen changed. */
    fun redraw() {
        if (version >= 7) attach()
    }

    private fun attach() {
        if (remote == null || !isAttached) return
        val params = activity.window.attributes
        if (version < 3) {
            call(WINDOW_ATTACHED) {
                writeParcelableArgument(params)
                writeStrongBinder(answers)
                writeInt(OPTIONS)
            }
        } else {
            val config = Bundle().apply {
                putParcelable("layout_params", params)
                putParcelable("configuration", activity.resources.configuration)
                putInt("client_options", OPTIONS)
            }
            call(WINDOW_ATTACHED_2) {
                writeParcelableArgument(config)
                writeStrongBinder(answers)
            }
        }
        sendActivityState()
    }

    fun startScroll() = call(START_SCROLL)

    fun scroll(progress: Float) = call(ON_SCROLL) { writeFloat(progress) }

    fun endScroll() = call(END_SCROLL)

    fun show() = call(OPEN_OVERLAY) { writeInt(ANIMATED) }

    fun hide(millis: Int) = call(CLOSE_OVERLAY) { writeInt(if (millis > 0) millis.coerceAtMost(MAX_MILLIS) shl 2 or ANIMATED else 0) }

    private fun setRemote(service: IBinder?) {
        remote = service
        if (service == null) setReady(false) else attach()
    }

    private fun setReady(isReady: Boolean) {
        if (this.isReady == isReady) return
        this.isReady = isReady
        listener.onReadyChange(isReady)
    }

    /** Doesn't wait for the other app. */
    private inline fun call(code: Int, arguments: Parcel.() -> Unit = {}) {
        val service = remote ?: return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(WINDOW_INTERFACE)
            data.arguments()
            service.transact(code, data, null, IBinder.FLAG_ONEWAY)
        } catch (e: RemoteException) {
            Log.d(TAG, "$packageName has stopped", e)
        } finally {
            data.recycle()
        }
    }

    private fun Parcel.writeParcelableArgument(value: Parcelable) {
        writeInt(1)
        value.writeToParcel(this, 0)
    }

    /** What the app reports, on any thread. */
    private class Answers(var window: FeedWindow?) : Binder() {
        private val main = Handler(Looper.getMainLooper())

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                INTERFACE_TRANSACTION -> reply?.writeString(ANSWER_INTERFACE)

                PROGRESS_CHANGED -> {
                    data.enforceInterface(ANSWER_INTERFACE)
                    val progress = data.readFloat()
                    main.post { window?.run { if (isReady) listener.onProgress(progress) } }
                }

                STATUS_CHANGED -> {
                    data.enforceInterface(ANSWER_INTERFACE)
                    val isReady = data.readInt() and 1 != 0
                    main.post { window?.setReady(isReady) }
                }

                else -> return super.onTransact(code, data, reply, flags)
            }
            return true
        }
    }

    private inner class Connection(private val flags: Int) : ServiceConnection {
        private var isBound = false

        fun bind() {
            if (isBound) return
            isBound = try {
                activity.bindService(LeftPages.getWindowIntent(activity, packageName), this, flags)
            } catch (e: SecurityException) {
                Log.w(TAG, "$packageName doesn't allow this launcher", e)
                false
            }
        }

        fun unbind() {
            if (!isBound) return
            activity.unbindService(this)
            isBound = false
        }

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (this === lasting) setRemote(service)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            if (this === lasting) setRemote(null)
        }

        /** The app was updated or removed. Android doesn't connect again by itself then. */
        override fun onBindingDied(name: ComponentName) {
            onServiceDisconnected(name)
            unbind()
            if (activityState and STARTED != 0) bind()
        }
    }

    private companion object {
        const val TAG = "FeedWindow"
        const val WINDOW_INTERFACE = "com.google.android.libraries.launcherclient.ILauncherOverlay"
        const val ANSWER_INTERFACE = "com.google.android.libraries.launcherclient.ILauncherOverlayCallback"

        // Calls to the app
        const val START_SCROLL = 1
        const val ON_SCROLL = 2
        const val END_SCROLL = 3
        const val WINDOW_ATTACHED = 4
        const val WINDOW_DETACHED = 5
        const val CLOSE_OVERLAY = 6
        const val ON_PAUSE = 7
        const val ON_RESUME = 8
        const val OPEN_OVERLAY = 9
        const val WINDOW_ATTACHED_2 = 14
        const val SET_ACTIVITY_STATE = 16

        // Calls from the app
        const val PROGRESS_CHANGED = 1
        const val STATUS_CHANGED = 2

        // What the activity is doing
        const val STARTED = 1
        const val RESUMED = 2

        /** Show the page, and what goes with it. */
        const val OPTIONS = 1 or 2 or 4 or 8
        const val ANIMATED = 1
        const val MAX_MILLIS = 2047
    }
}
