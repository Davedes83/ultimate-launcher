package app.ultimatelauncher.system

import android.app.ActivityTaskManager
import android.graphics.Bitmap
import android.os.RemoteException
import android.util.Log
import android.window.TaskSnapshot
import java.lang.reflect.InvocationTargetException

/** The pictures of the recent apps. Since Android 17, another part of the system has them. */
object TaskPictures {
    private const val TAG = "TaskPictures"

    @JvmStatic
    @Throws(RemoteException::class)
    fun get(task: Int, isSmall: Boolean): TaskSnapshot? {
        if (!AndroidVersion.ATLEAST_CINNAMON_BUN) return ActivityTaskManager.getService().getTaskSnapshot(task, isSmall)
        return askManager { manager ->
            val size = manager.javaClass.getMethod("convertRetrieveFlag", BOOLEAN).invoke(null, isSmall)
            manager.javaClass.getMethod("getTaskSnapshot", INT, INT).invoke(manager, task, size)
        }
    }

    /** Makes a new one, which Android also keeps. */
    @JvmStatic
    @Throws(RemoteException::class)
    fun take(task: Int): TaskSnapshot? {
        if (!AndroidVersion.ATLEAST_CINNAMON_BUN) return ActivityTaskManager.getService().takeTaskSnapshot(task, true)
        return askManager { it.javaClass.getMethod("takeTaskSnapshot", INT, BOOLEAN).invoke(it, task, true) }
    }

    private val INT = Int::class.javaPrimitiveType
    private val BOOLEAN = Boolean::class.javaPrimitiveType

    private fun askManager(block: (Any) -> Any?): TaskSnapshot? = try {
        block(Class.forName("android.window.TaskSnapshotManager").getMethod("getInstance").invoke(null)!!) as? TaskSnapshot
    } catch (e: InvocationTargetException) {
        (e.targetException as? RemoteException)?.let { throw it }
        Log.w(TAG, "Android has no picture", e.targetException)
        null
    } catch (e: ReflectiveOperationException) {
        Log.w(TAG, "There are no pictures", e)
        null
    }

    /** For Android 17 and later. The [picture] can't be used anymore after it. */
    fun toBitmap(picture: TaskSnapshot): Bitmap? = try {
        val bitmap = picture.call("wrapToBitmap") as? Bitmap
        val density = picture.call("getDensityDpi") as? Int
        if (bitmap != null && density != null && density > 0) bitmap.density = density
        bitmap
    } finally {
        picture.call("closeBuffer")
    }

    private fun TaskSnapshot.call(method: String): Any? = try {
        javaClass.getMethod(method).invoke(this)
    } catch (e: ReflectiveOperationException) {
        Log.w(TAG, "$method doesn't work", e)
        null
    }
}
