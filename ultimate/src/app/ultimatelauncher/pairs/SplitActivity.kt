package app.ultimatelauncher.pairs

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toDrawable
import com.android.launcher3.R

/**
 * Opens two apps in split screen.
 *
 * Only apps of the system may ask Android for a split screen with two other apps. But every
 * visible window may open an app next to itself, and what it opens after that takes its own place.
 * So this window, which shows nothing, opens the second app next to itself, then the first one in
 * its own place, and is gone.
 */
class SplitActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var isSecondOpen = false
    private var isFirstOpen = false
    private val entering = Runnable { openSecond() }
    private val waiting = Runnable { openFirst() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            // Android closed it halfway, for example because the screen turned off
            finish()
            return
        }
        handler.postDelayed(entering, ENTER_TIMEOUT)
        window.decorView.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) onSplit()
        }
    }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        openSecond()
    }

    /**
     * While this window is still opening, Android would see both as one step. Then the second app
     * gets its half of the screen, but this window never gets the other one.
     */
    private fun openSecond() {
        if (isSecondOpen) return
        isSecondOpen = true
        handler.removeCallbacks(entering)
        open(SECOND, Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        openFirstAfter(TIMEOUT)
        onSplit()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        onSplit()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        onSplit()
    }

    /**
     * The split moves to the middle of the screen at first. An app that opens before it is there
     * can end the split, so this starts to wait again with every new size.
     */
    private fun onSplit() {
        if (!isInMultiWindowMode || !isSecondOpen || isFirstOpen) return
        showIcon()
        openFirstAfter(SETTLE_TIME)
    }

    private fun openFirstAfter(time: Long) {
        handler.removeCallbacks(waiting)
        handler.postDelayed(waiting, time)
    }

    /** Looks like the first app is already opening. */
    private fun showIcon() {
        if (findViewById<View>(android.R.id.icon) != null) return
        val app = getApp(FIRST) ?: return
        val icon = ImageView(this)
        icon.id = android.R.id.icon
        try {
            icon.setImageDrawable(packageManager.getActivityIcon(app))
        } catch (_: PackageManager.NameNotFoundException) {
            return
        }
        val size = (ICON_SIZE * resources.displayMetrics.density).toInt()
        window.setBackgroundDrawable(getColor(R.color.split_background).toDrawable())
        setContentView(FrameLayout(this).apply { addView(icon, FrameLayout.LayoutParams(size, size, Gravity.CENTER)) })
    }

    private fun openFirst() {
        if (isFirstOpen) return
        isFirstOpen = true
        if (!isInMultiWindowMode) Toast.makeText(this, R.string.app_pair_no_split, Toast.LENGTH_LONG).show()
        open(FIRST, 0)
        finish()
    }

    private fun getApp(extra: String) = IntentCompat.getParcelableExtra(intent, extra, ComponentName::class.java)

    private fun open(extra: String, flags: Int) {
        val app = getApp(extra) ?: return
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or flags)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Can't open $app", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't open $app", e)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SplitActivity"
        private const val FIRST = "first"
        private const val SECOND = "second"
        private const val ENTER_TIMEOUT = 800L
        private const val TIMEOUT = 2000L
        private const val SETTLE_TIME = 350L
        private const val ICON_SIZE = 72

        fun createIntent(context: Context, first: ComponentName, second: ComponentName): Intent = Intent(context, SplitActivity::class.java)
            .putExtra(FIRST, first)
            .putExtra(SECOND, second)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
