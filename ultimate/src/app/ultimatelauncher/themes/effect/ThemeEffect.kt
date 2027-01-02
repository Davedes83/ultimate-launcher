package app.ultimatelauncher.themes.effect

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.Window
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.Theme
import app.ultimatelauncher.themes.ThemeChanger
import app.ultimatelauncher.themes.ThemeResult
import com.android.launcher3.Utilities
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * After the user has applied a theme, the settings turn into dust and the new home screen is behind them. It can take
 * longer than the settings are there, because Android starts them again for new colors.
 */
object ThemeEffect {
    private const val TAG = "ThemeEffect"

    /** If the home screen isn't there by then, something else has happened in the meantime. */
    private const val PATIENCE = 4_000L

    /** A few frames. */
    private const val UNTIL_DRAWN = 80L
    private const val UNTIL_STARTED = 1_000L
    private const val UNTIL_HIDDEN = 800L

    private val scope = MainScope()

    /** The windows that the picture is made of, from the back to the front. */
    private var screen = WeakReference<Window>(null)
    private var sheet = WeakReference<Window>(null)

    private class Waiting(val picture: Bitmap, val since: Long)

    private var waiting: Waiting? = null

    /** The settings with the picture in front of them, until a home screen shows it. */
    private var covered: Activity? = null
    private var homeStart: CompletableDeferred<Unit>? = null

    /** The picture for a home screen that comes now. */
    internal val picture: Bitmap? get() = waiting?.takeIf { SystemClock.uptimeMillis() - it.since < PATIENCE }?.picture

    fun onScreen(window: Window) {
        screen = WeakReference(window)
    }

    fun onSheet(window: Window?) {
        sheet = WeakReference(window)
    }

    fun isWanted(context: Context) = UltimateSettings.get(context).themeEffect.value && !LessMotion.isOn(context) && ValueAnimator.areAnimatorsEnabled() && HomeActivity.current != null && isDefaultHome(context)

    private fun isDefaultHome(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
    }

    /**
     * Applies the [theme] and goes to the home screen with the effect. This goes on if the settings are closed.
     * [onCovered] is for closing the sheet, because there's a picture of it behind it.
     */
    fun apply(context: Context, theme: Theme, withWallpaper: Boolean, onCovered: () -> Unit): Job {
        val app = context.applicationContext
        return scope.launch {
            val result = ThemeChanger.apply(app, theme, withWallpaper)
            if (result != ThemeResult.DONE) Toast.makeText(app, result.text, Toast.LENGTH_LONG).show()
            if (result != ThemeResult.NOTHING_CHANGED) show(app, onCovered)
        }
    }

    private suspend fun show(context: Context, onCovered: () -> Unit) {
        // The user may have left the settings
        val window = screen.get()?.takeIf { it.isShown } ?: return
        val picture = window.copy() ?: return
        sheet.get()?.takeIf { it.isShown }?.copy()?.let { Canvas(picture).drawBitmap(it, 0f, 0f, null) }
        waiting = Waiting(picture, SystemClock.uptimeMillis())
        val activity = window.context.findActivity()
        if (Utilities.ATLEAST_R && activity is SettingsActivity && revealHome(activity, picture, onCovered)) return
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        (activity ?: context).startActivity(home, ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle())
        // The sheet would close in front of the user otherwise
        delay(UNTIL_HIDDEN)
    }

    /**
     * Android always moves the settings out of the screen when another app opens. So they only get transparent, and the
     * home screen behind them has the same picture. Returns false if it isn't right behind them.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun revealHome(activity: Activity, picture: Bitmap, onCovered: () -> Unit): Boolean {
        val decor = activity.window.decorView as? ViewGroup ?: return false
        val cover = Cover(activity, picture)
        val isDrawn = CompletableDeferred<Unit>()
        decor.viewTreeObserver.registerFrameCommitCallback { isDrawn.complete(Unit) }
        decor.addView(cover, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        withTimeoutOrNull(UNTIL_DRAWN) { isDrawn.await() }
        onCovered()
        delay(UNTIL_DRAWN)
        val start = CompletableDeferred<Unit>().also { homeStart = it }
        covered = activity
        activity.setTranslucent(true)
        val isThere = withTimeoutOrNull(UNTIL_STARTED) { start.await() } != null
        homeStart = null
        if (!isThere) {
            covered = null
            activity.setTranslucent(false)
            decor.removeView(cover)
        }
        return isThere
    }

    @SuppressLint("ViewConstructor")
    private class Cover(context: Context, private val picture: Bitmap) : View(context) {
        override fun onDraw(canvas: Canvas) {
            if (!picture.isRecycled) canvas.drawBitmap(picture, 0f, 0f, null)
        }
    }

    private val Window.isShown get() = decorView.run { isAttachedToWindow && windowVisibility == View.VISIBLE && width > 0 && height > 0 }

    private fun Context.findActivity() = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.firstOrNull { it is Activity }

    private suspend fun Window.copy(): Bitmap? = suspendCancellableCoroutine { waiting ->
        val bitmap = createBitmap(decorView.width, decorView.height)
        try {
            PixelCopy.request(this, bitmap, { result -> waiting.resume(bitmap.takeIf { result == PixelCopy.SUCCESS }) }, Handler(Looper.getMainLooper()))
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "There's nothing to copy", e)
            waiting.resume(null)
        }
    }

    /**
     * Every home screen calls this when it starts. Often it starts again right after the first time because of the new
     * theme. Until the last one is ready, all of them only show the picture.
     */
    fun start(home: HomeActivity) {
        homeStart?.complete(Unit)
        val picture = picture ?: return
        DustView(home, picture).show()
    }

    /** The home screen shows the picture now. */
    internal fun onDone() {
        waiting = null
        val settings = covered ?: return
        covered = null
        // First invisible, so there's nothing that Android could move
        settings.setVisible(false)
        settings.window.decorView.postDelayed(settings::finish, UNTIL_DRAWN)
    }
}
