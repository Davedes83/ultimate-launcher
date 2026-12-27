package app.ultimatelauncher.themes

import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.UltimateSettings
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * The values of some settings, by the key of each setting. One that isn't in it has its default.
 *
 * It can come from somebody else, so nothing in it has to make sense.
 */
class Look private constructor(private val values: Map<String, Any>) {

    operator fun <T> get(setting: Setting<T>): T = values[setting.key]?.let(setting::read) ?: setting.defaultValue

    operator fun contains(setting: Setting<*>) = setting.key in values

    fun <T> with(setting: Setting<T>, value: T) = Look(setting.write(value)?.let { values + (setting.key to it) } ?: (values - setting.key))

    fun without(vararg settings: Setting<*>) = Look(values - settings.map { it.key }.toSet())

    /** The same with the [settings] of another one. */
    fun withOnes(other: Look, settings: List<Setting<*>>): Look {
        val keys = settings.map { it.key }.toSet()
        return Look(values - keys + other.values.filterKeys { it in keys })
    }

    /** Sets all [settings], also the ones that aren't in this look. */
    fun restore(settings: List<Setting<*>>) = settings.forEach { it.restore(values[it.key]) }

    /** Leaves out what isn't one of the [settings] or can't be read. */
    fun onlyValid(settings: List<Setting<*>>) = Look(settings.mapNotNull { setting -> values[setting.key]?.takeIf { setting.read(it) != null }?.let { setting.key to it } }.toMap())

    fun toJson() = JsonObject(
        values.mapValues { (_, value) ->
            when (value) {
                is Boolean -> JsonPrimitive(value)
                is Number -> JsonPrimitive(value)
                else -> JsonPrimitive(value.toString())
            }
        },
    )

    fun toText() = toJson().toString()

    override fun equals(other: Any?) = other is Look && values == other.values

    override fun hashCode() = values.hashCode()

    /** Makes a look out of single values. Everything else has its default. */
    class Builder {
        private val values = mutableMapOf<String, Any>()

        infix fun <T> Setting<T>.to(value: T) {
            write(value)?.let { values[key] = it } ?: values.remove(key)
        }

        fun build() = Look(values.toMap())
    }

    companion object {
        val NONE = Look(emptyMap())

        inline fun build(block: Builder.() -> Unit) = Builder().apply(block).build()

        /** How the [settings] are now. */
        fun of(settings: List<Setting<*>>) = Look(settings.mapNotNull { setting -> setting.saved?.let { setting.key to it } }.toMap())

        /** What themes only change if they say so. Otherwise it stays as the user wants it. */
        fun getPersonal(s: UltimateSettings): List<Setting<*>> = listOf(s.smartspacePosition, s.glanceStyle, s.showNotificationCount)

        fun now(s: UltimateSettings) = of(s.look).let {
            // The default depends on what the user did before
            it.with(s.hasSeveralFonts, s.hasSeveralFonts.value)
                // One can only go back to these if they're always there
                .with(s.smartspacePosition, s.smartspacePosition.value)
                .with(s.glanceStyle, s.glanceStyle.value)
                .with(s.showNotificationCount, s.showNotificationCount.value)
        }

        /** Whether everything is still [as][before] it was. Older versions didn't always save all settings. */
        fun isStill(s: UltimateSettings, before: Look) = now(s).without(*getPersonal(s).filterNot { it in before }.toTypedArray()) == before

        fun of(json: JsonObject) = Look(
            json.mapNotNull { (key, value) ->
                val single = value as? JsonPrimitive ?: return@mapNotNull null
                val saved: Any? = if (single.isString) single.content else single.booleanOrNull ?: single.intOrNull ?: single.floatOrNull
                saved?.let { key to it }
            }.toMap(),
        )

        fun parse(text: String): Look? = runCatching { of(SettingsFile.JSON.parseToJsonElement(text).jsonObject) }.getOrNull()
    }
}
