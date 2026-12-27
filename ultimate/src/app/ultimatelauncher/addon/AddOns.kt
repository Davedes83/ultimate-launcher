package app.ultimatelauncher.addon

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.util.SandboxContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runInterruptible

/** An installed app that adds results to the search. */
class AddOn(
    val packageName: String,
    val authority: String,
    val label: String,
    val icon: Drawable,
)

/** Finds add-ons and asks them for results. See ultimate/ADDONS.md. */
class AddOns private constructor(private val context: Context) {

    class Result(val addOn: AddOn, val title: String, val subtitle: String?, val icon: Icon?, val intent: PendingIntent)

    private val prefs = UltimateSettings.get(context)
    private val mutableChanges = MutableStateFlow(0)

    /** Changes when an add-on was installed, updated or removed. */
    val changes = mutableChanges.asStateFlow()

    @Volatile
    private var addOns: List<AddOn>? = null

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val packageName = intent.data?.schemeSpecificPart
                // Other apps are updated all the time
                val wasAddOn = getAll().any { it.packageName == packageName }
                addOns = null
                if (wasAddOn || packageName == OLD_ONLINE_PACKAGE || getAll().any { it.packageName == packageName }) refresh()
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun refresh() = mutableChanges.update { it + 1 }

    fun getAll(): List<AddOn> = addOns ?: findAddOns().also { addOns = it }

    /** An add-on gets what the user types, so it's off until the user turns it on. */
    fun isEnabled(addOn: AddOn) = addOn.packageName in prefs.enabledAddOns.value

    private fun findAddOns(): List<AddOn> {
        val packageManager = context.packageManager
        return packageManager.queryIntentContentProviders(Intent(AddOnContract.ACTION_ADD_ON), 0).mapNotNull { info ->
            val provider = info.providerInfo ?: return@mapNotNull null
            if (!provider.exported || provider.packageName == context.packageName || provider.packageName == OLD_ONLINE_PACKAGE) return@mapNotNull null
            AddOn(
                packageName = provider.packageName,
                authority = provider.authority.substringBefore(';'),
                label = info.loadLabel(packageManager).toString(),
                icon = info.loadIcon(packageManager),
            )
        }
    }

    /** What the add-on can do and where its settings are, or null if it doesn't answer. */
    suspend fun describe(addOn: AddOn): Bundle? = call(addOn, AddOnContract.METHOD_DESCRIBE)

    /** Results of the add-on for what the user typed. */
    suspend fun search(addOn: AddOn, query: String): List<Result> {
        val results = call(addOn, AddOnContract.METHOD_SEARCH, query) ?: return emptyList()
        return BundleCompat.getParcelableArrayList(results, AddOnContract.KEY_RESULTS, Bundle::class.java).orEmpty().take(MAX_RESULTS).mapNotNull {
            it.classLoader = javaClass.classLoader
            val title = it.getString(AddOnContract.RESULT_TITLE) ?: return@mapNotNull null
            val intent = it.get<PendingIntent>(AddOnContract.RESULT_INTENT) ?: return@mapNotNull null
            Result(addOn, title, it.getString(AddOnContract.RESULT_SUBTITLE), it.get<Icon>(AddOnContract.RESULT_ICON), intent)
        }
    }

    /** The launcher must survive whatever an add-on does. */
    private suspend fun call(addOn: AddOn, method: String, argument: String? = null): Bundle? = runInterruptible(Dispatchers.IO) {
        try {
            val uri = Uri.Builder().scheme("content").authority(addOn.authority).build()
            // An unstable client, because the launcher would be killed together with the add-on otherwise
            context.contentResolver.acquireUnstableContentProviderClient(uri)?.use { client ->
                client.call(method, argument, null)?.apply { classLoader = AddOns::class.java.classLoader }
            }
        } catch (e: Exception) {
            if (e is InterruptedException) throw e
            Log.w(TAG, "${addOn.packageName} didn't answer $method", e)
            null
        }
    }

    private inline fun <reified T : Parcelable> Bundle.get(key: String): T? = BundleCompat.getParcelable(this, key, T::class.java)

    companion object {
        private const val TAG = "AddOns"
        private const val MAX_RESULTS = 5

        /** Went online for the launcher in 0.5.0 and 0.6.0. */
        const val OLD_ONLINE_PACKAGE = "app.ultimatelauncher.online"

        @Volatile
        private var instance: AddOns? = null

        fun getInstance(context: Context): AddOns {
            // A preview of the home screen has its own preferences
            if (context is SandboxContext) return AddOns(context)
            return instance ?: synchronized(this) {
                instance ?: AddOns(context.applicationContext).also { instance = it }
            }
        }
    }
}
