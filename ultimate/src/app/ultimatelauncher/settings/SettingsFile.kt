package app.ultimatelauncher.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import com.android.launcher3.InvariantDeviceProfile.GridOption
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.Json
import org.json.JSONObject

/** A file with settings. It's read once, and later only written to. */
internal class SettingsFile(private val file: SharedPreferences, private val reloader: Reloader) {

    private val values = ConcurrentHashMap<String, Any>()
    private val settings = ConcurrentHashMap<String, Setting<*>>()

    // Android only keeps a weak reference to it
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> onFileChanged(key) }

    init {
        file.all.forEach { (key, value) -> if (value != null) values[key] = value }
        file.registerOnSharedPreferenceChangeListener(listener)
    }

    operator fun get(key: String): Any? = values[key]

    val keys: Set<String> get() = values.keys.toSet()

    /** Saves a boolean, number, text or set of texts. Null removes it. */
    @Synchronized
    operator fun set(key: String, value: Any?) {
        if (value == null) values.remove(key) else values[key] = value
        file.edit { put(key, value) }
    }

    /** Google's code also changes some of the settings. */
    private fun onFileChanged(key: String?) {
        if (key != null && !settings.containsKey(key)) return
        val changed = synchronized(this) {
            val all = file.all
            settings.values.filter { (key == null || it.key == key) && all[it.key] != values[it.key] }.onEach { setting ->
                all[setting.key]?.let { values[setting.key] = it } ?: values.remove(setting.key)
            }
        }
        changed.forEach { it.reload() }
    }

    /** Waits until everything is in the file. */
    fun flush() {
        file.edit().commit()
    }

    // The kinds of settings

    private fun <S : Setting<*>> S.register(): S = also { settings[key] = it }

    fun <T> custom(
        key: String,
        getDefault: () -> T,
        parse: (Any) -> T?,
        format: (T) -> Any?,
        reload: Array<out Reload>,
        onChange: (T) -> Unit = {},
    ): Setting<T> = Setting(this, key, getDefault, parse, format) {
        onChange(it)
        reloader.request(reload)
    }.register()

    fun flag(key: String, default: Boolean, vararg reload: Reload, onChange: (Boolean) -> Unit = {}): Setting<Boolean> = custom(key, { default }, { it as Boolean }, { it }, reload, onChange)

    fun number(key: String, default: Int, vararg reload: Reload, onChange: (Int) -> Unit = {}): Setting<Int> = number(key, { default }, *reload, onChange = onChange)

    fun number(key: String, getDefault: () -> Int, vararg reload: Reload, onChange: (Int) -> Unit = {}): Setting<Int> = custom(key, getDefault, { (it as Number).toInt() }, { it }, reload, onChange)

    fun decimal(key: String, default: Float, vararg reload: Reload): Setting<Float> = custom(key, { default }, { (it as Number).toFloat() }, { it }, reload)

    fun text(key: String, default: String, vararg reload: Reload): Setting<String> = custom(key, { default }, { it as String }, { it }, reload)

    fun texts(key: String, vararg reload: Reload): Setting<Set<String>> = custom(key, { emptySet() }, { texts -> (texts as Set<*>).map { it as String }.toSet() }, { it }, reload)

    /** Something that is saved as a text. */
    fun <T> parsed(
        key: String,
        getDefault: () -> T,
        parse: (String) -> T?,
        format: (T) -> String?,
        vararg reload: Reload,
        onChange: (T) -> Unit = {},
    ): Setting<T> = custom(key, getDefault, { parse(it as String) }, format, reload, onChange)

    inline fun <reified T : Enum<T>> choice(key: String, default: T, vararg reload: Reload): Setting<T> = parsed(key, { default }, { name -> enumValues<T>().firstOrNull { it.name == name } }, { it.name }, *reload)

    inline fun <reified T> json(key: String, default: T, vararg reload: Reload): Setting<T> = parsed(key, { default }, { JSON.decodeFromString<T>(it) }, { value -> value?.let { JSON.encodeToString(it) } }, *reload)

    fun grid(key: String, vararg reload: Reload, getDefault: GridOption.() -> Int) = GridSetting(number(key, GridSetting.AUTOMATIC, *reload), getDefault)

    fun <K : Any, V : Any> map(key: String, parseKey: (String) -> K?, parseValue: (String) -> V?, vararg reload: Reload): MapSetting<K, V> = MapSetting(
        file = this,
        key = key,
        parse = { text ->
            val json = JSONObject(text as String)
            buildMap<K, V> {
                json.keys().forEach { name ->
                    val itemKey = parseKey(name)
                    val value = parseValue(json.getString(name))
                    if (itemKey != null && value != null) put(itemKey, value)
                }
            }
        },
        format = { map -> JSONObject(map.map { (key, value) -> key.toString() to value.toString() }.toMap()).toString() },
        onChange = { reloader.request(reload) },
    ).register()

    companion object {
        /** Settings of a newer version may have more in them. */
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

internal fun SharedPreferences.Editor.put(key: String, value: Any?) {
    when (value) {
        null -> remove(key)
        is Boolean -> putBoolean(key, value)
        is Int -> putInt(key, value)
        is Long -> putLong(key, value)
        is Float -> putFloat(key, value)
        is String -> putString(key, value)
        is Set<*> -> putStringSet(key, value.map { it as String }.toSet())
        else -> error("A setting can't be a ${value.javaClass}")
    }
}
