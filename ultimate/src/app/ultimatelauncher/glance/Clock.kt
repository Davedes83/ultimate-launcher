package app.ultimatelauncher.glance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow

private const val MINUTE_MS = 60_000L

/** Right now, and then at the start of every minute. */
fun everyMinute(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
    }
}

/** Something that the system tells all apps. The last one comes right away if the system keeps it. */
fun Context.listenTo(vararg actions: String): Flow<Intent> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(intent)
        }
    }
    val filter = IntentFilter().apply { actions.forEach(::addAction) }
    ContextCompat.registerReceiver(this@listenTo, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    awaitClose { unregisterReceiver(receiver) }
}
