package app.ultimatelauncher.system

import android.app.Activity
import android.app.ActivityClient
import android.app.ActivityOptions
import android.app.IApplicationThread
import android.content.Context
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import android.view.IWindowManager
import android.view.InputChannel
import android.view.RemoteAnimationAdapter
import android.window.IRemoteTransition
import android.window.RemoteTransition
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy

/** Functions of Android that aren't made for apps, and that aren't the same in every version. */
object SystemCalls {
    private const val TAG = "SystemCalls"

    /** Used if Android can't tell when an animation is over. */
    private const val LONGEST_ANIMATION = 500L

    private val customAnimation: Method? by lazy {
        ActivityOptions::class.java.declaredMethods.firstOrNull { method ->
            method.name == "makeCustomAnimation" && method.parameterTypes.any { it.isFinishedListener }
        }
    }
    private val Class<*>.isFinishedListener get() = simpleName == "OnAnimationFinishedListener"

    /** Opens the next screen without a movement of its own. [onShown] runs on the main thread when it's there. */
    @JvmStatic
    fun makeStillAnimation(context: Context, onShown: Runnable): ActivityOptions {
        val handler = Handler(Looper.getMainLooper())
        val method = customAnimation
        if (method != null) {
            // The number of parameters and what the listener gets are different, but not what they are for
            val values = method.parameterTypes.map { type ->
                when {
                    type == Context::class.java -> context
                    type == Handler::class.java -> handler
                    type == Int::class.javaPrimitiveType -> 0
                    type.isFinishedListener -> Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> onShown.run() }
                    else -> null
                }
            }
            try {
                return method.invoke(null, *values.toTypedArray()) as ActivityOptions
            } catch (e: ReflectiveOperationException) {
                Log.w(TAG, "Android doesn't tell when an animation is over", e)
            }
        }
        handler.postDelayed(onShown, LONGEST_ANIMATION)
        return ActivityOptions.makeCustomAnimation(context, 0, 0)
    }

    /** Opens the next screen with an animation that the launcher does itself. */
    @JvmStatic
    fun makeOwnAnimation(animation: RemoteAnimationAdapter, transition: RemoteTransition?): ActivityOptions = if (AndroidVersion.ATLEAST_T) {
        ActivityOptions.makeRemoteAnimation(animation, transition)
    } else {
        ActivityOptions.makeRemoteAnimation(animation)
    }

    /** Null on versions of Android that don't have it. The [name] is only for finding errors. */
    @JvmStatic
    fun makeTransition(transition: IRemoteTransition, thread: IApplicationThread, name: String): RemoteTransition? = when {
        AndroidVersion.ATLEAST_U -> RemoteTransition(transition, thread, name)

        AndroidVersion.ATLEAST_S -> try {
            RemoteTransition::class.java.getConstructor(IRemoteTransition::class.java, IApplicationThread::class.java).newInstance(transition, thread)
        } catch (e: ReflectiveOperationException) {
            Log.w(TAG, "There is no transition", e)
            null
        }

        else -> null
    }

    /** The home screen looks different now, so its old picture may not be shown anymore. */
    @JvmStatic
    fun invalidateHomeTaskSnapshot(home: Activity) {
        if (!AndroidVersion.ATLEAST_S) return
        try {
            ActivityClient.getInstance().invalidateHomeTaskSnapshot(home.activityToken)
        } catch (e: RuntimeException) {
            Log.w(TAG, "The picture of the home screen stays", e)
        } catch (e: LinkageError) {
            Log.w(TAG, "The picture of the home screen stays", e)
        }
    }

    /** Lets the launcher get the touches that belong to another window. */
    @JvmStatic
    @Throws(RemoteException::class)
    fun createInputConsumer(windows: IWindowManager, token: IBinder, name: String, display: Int): InputChannel? {
        if (!AndroidVersion.ATLEAST_CINNAMON_BUN) return InputChannel().also { windows.createInputConsumer(token, name, display, it) }
        val method = IWindowManager::class.java.getMethod("createInputConsumer", IBinder::class.java, String::class.java, Int::class.javaPrimitiveType)
        return try {
            method.invoke(windows, token, name, display) as? InputChannel
        } catch (e: InvocationTargetException) {
            throw e.targetException
        }
    }
}
