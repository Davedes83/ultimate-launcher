package app.ultimatelauncher.settings

import android.view.View
import androidx.core.util.Consumer
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.android.launcher3.InvariantDeviceProfile.GridOption
import com.android.launcher3.util.SafeCloseable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * One thing that the user can set. [value] is kept in memory, so it can be read on any thread and as
 * often as needed, and it changes right away with [set].
 */
open class Setting<T> internal constructor(
    private val file: SettingsFile,
    val key: String,
    getDefault: () -> T,
    /** Returns null if the saved value can't be used. Then it's the default. */
    private val parse: (Any) -> T?,
    /** Returns a value for [SettingsFile.set]. */
    private val format: (T) -> Any?,
    private val onChange: (T) -> Unit,
) {
    val defaultValue: T by lazy(getDefault)
    private val state by lazy { MutableStateFlow(load()) }

    val value: T get() = state.value

    /** The value now, and after each change. */
    val flow: StateFlow<T> get() = state.asStateFlow()

    val isSet get() = file[key] != null

    private fun load(): T = file[key]?.let { runCatching { parse(it) }.getOrNull() } ?: defaultValue

    fun set(value: T) {
        val old = state.value
        file[key] = format(value)
        state.value = value
        if (value != old) onChange(value)
    }

    fun reset() {
        file[key] = null
        val old = state.value
        state.value = defaultValue
        if (defaultValue != old) onChange(defaultValue)
    }

    // Values that come from a theme

    /** The value as it is in the file, or null if it isn't set. */
    internal val saved: Any? get() = file[key]

    /** Returns null if this can't be a value of the setting. */
    internal fun read(saved: Any): T? = runCatching { parse(saved) }.getOrNull()

    /** Returns what [saved] would be with this [value]. */
    internal fun write(value: T): Any? = format(value)

    /** Takes a value of [saved]. Null, or one that can't be used, is the default. */
    internal fun restore(saved: Any?) {
        if (saved == this.saved) return
        val new = saved?.let(::read)
        if (new == null) reset() else set(new)
    }

    /** Something else changed the file. */
    internal fun reload() {
        val old = state.value
        val new = load()
        state.value = new
        if (new != old) onChange(new)
    }

    /** Runs [block] with the value now, and after each change. */
    fun observe(scope: CoroutineScope, block: (T) -> Unit): Job {
        val changes = Changes(block)
        block(changes.last)
        return scope.launch { changes.collect() }
    }

    /** Runs [block] with the value now, and after each change until [owner] is destroyed. */
    fun observe(owner: LifecycleOwner, block: Consumer<T>) {
        observe(owner.lifecycleScope) { block.accept(it) }
    }

    /** Runs [block] with the value now, and after each change while [view] is on the screen. */
    fun observe(view: View, block: Consumer<T>) {
        val changes = Changes { block.accept(it) }
        block.accept(changes.last)
        whileAttached(view) { changes.collect() }
    }

    /** Runs [block] after each change until [owner] is destroyed. */
    fun onChange(owner: LifecycleOwner, block: Runnable) {
        val changes = Changes { block.run() }
        owner.lifecycleScope.launch { changes.collect() }
    }

    /**
     * Runs [block] after each change while [view] is on the screen, or once it's back on it.
     *
     * @return close it if the view stays, but doesn't need this any more.
     */
    fun onChange(view: View, block: Runnable): SafeCloseable {
        val changes = Changes { block.run() }
        return whileAttached(view) { changes.collect() }
    }

    /** Runs [block] on the main thread after each change, until it's closed. */
    fun onChange(block: Runnable): SafeCloseable {
        val changes = Changes { block.run() }
        val scope = MainScope()
        scope.launch { changes.collect() }
        return SafeCloseable { scope.cancel() }
    }

    /** Remembers the last value that [block] knows, so it neither misses a change nor gets one twice. */
    private inner class Changes(private val block: (T) -> Unit) {
        var last = value
            private set

        suspend fun collect() {
            flow.collect {
                if (it != last) {
                    last = it
                    block(it)
                }
            }
        }
    }

    private fun whileAttached(view: View, block: suspend () -> Unit): SafeCloseable {
        val listener = object : View.OnAttachStateChangeListener {
            private var scope: CoroutineScope? = null

            override fun onViewAttachedToWindow(v: View) {
                scope = MainScope().also { it.launch { block() } }
            }

            override fun onViewDetachedFromWindow(v: View) {
                scope?.cancel()
                scope = null
            }
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) listener.onViewAttachedToWindow(view)
        return SafeCloseable {
            view.removeOnAttachStateChangeListener(listener)
            listener.onViewDetachedFromWindow(view)
        }
    }
}

/** A number that follows the grid until the user sets it. */
class GridSetting internal constructor(
    internal val setting: Setting<Int>,
    private val getDefault: GridOption.() -> Int,
) {
    val key get() = setting.key

    fun get(grid: GridOption): Int = setting.value.takeIf { it != AUTOMATIC } ?: grid.getDefault()

    fun getFlow(grid: GridOption): Flow<Int> = setting.flow.map { get(grid) }

    fun set(value: Int, grid: GridOption) = setting.set(if (value == grid.getDefault()) AUTOMATIC else value)

    internal companion object {
        const val AUTOMATIC = -1
    }
}

/** One value for each of several things, for example the name of each app. */
class MapSetting<K : Any, V : Any> internal constructor(
    file: SettingsFile,
    key: String,
    parse: (Any) -> Map<K, V>?,
    format: (Map<K, V>) -> Any?,
    onChange: (Map<K, V>) -> Unit,
) : Setting<Map<K, V>>(file, key, { emptyMap() }, parse, format, onChange) {

    operator fun get(key: K): V? = value[key]

    /** Null removes it. */
    @Synchronized
    operator fun set(key: K, value: V?) = set(if (value == null) this.value - key else this.value + (key to value))
}
