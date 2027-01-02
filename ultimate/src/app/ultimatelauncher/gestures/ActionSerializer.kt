package app.ultimatelauncher.gestures

import com.android.launcher3.util.ComponentKey
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Saves actions the same way since the first version, so that gestures survive updates and backups. An action that
 * this version doesn't know does nothing.
 */
object ActionSerializer : KSerializer<Action> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Action) = (encoder as JsonEncoder).encodeJsonElement(toJson(value))

    override fun deserialize(decoder: Decoder): Action = fromJson((decoder as JsonDecoder).decodeJsonElement().jsonObject) ?: SimpleAction.NOTHING

    private fun toJson(action: Action) = when (action) {
        is SimpleAction -> json(action.id)

        is OpenApp -> json(APP) {
            put("appName", action.name)
            putJsonObject("target") {
                put(TYPE, "app")
                put("key", action.app.toString())
            }
        }

        is OpenShortcut -> json(SHORTCUT) {
            put("app", action.app.toString())
            put("appName", action.appName)
            put("id", action.id)
            put("name", action.name)
        }

        is OpenWebsite -> json(WEBSITE) { put("address", action.address) }

        is OpenFolder -> json(FOLDER) {
            put("folder", action.id)
            put("name", action.name)
            put("isInDrawer", action.isInDrawer)
        }

        is PanelFolder -> json(PANEL_FOLDER) {
            put("folder", action.id)
            put("name", action.name)
            putJsonArray("apps") {
                action.apps.forEach { app ->
                    addJsonObject {
                        put("app", app.app.toString())
                        put("name", app.name)
                    }
                }
            }
        }

        is ShowWidget -> json(WIDGET) {
            put("widgetName", action.name)
            put("widget", action.widget.toString())
        }
    }

    private fun json(type: String, build: JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
        put(TYPE, type)
        build()
    }

    private fun fromJson(json: JsonObject): Action? = when (val type = json.text(TYPE)) {
        APP -> json["target"]?.jsonObject?.key("key")?.let { OpenApp(it, json.text("appName").orEmpty()) }

        SHORTCUT -> json.key("app")?.let { app ->
            json.text("id")?.let { OpenShortcut(app, json.text("appName").orEmpty(), it, json.text("name").orEmpty()) }
        }

        WEBSITE -> json.text("address")?.let(::OpenWebsite)

        FOLDER -> json.text("folder")?.toIntOrNull()?.let { OpenFolder(it, json.text("name").orEmpty(), json.text("isInDrawer").toBoolean()) }

        PANEL_FOLDER -> json.text("folder")?.toIntOrNull()?.let { id ->
            val apps = json["apps"]?.jsonArray.orEmpty().map { it.jsonObject }
            PanelFolder(id, json.text("name").orEmpty(), apps.mapNotNull { app -> app.key("app")?.let { OpenApp(it, app.text("name").orEmpty()) } })
        }

        WIDGET -> json.key("widget")?.let { ShowWidget(it, json.text("widgetName").orEmpty()) }

        else -> SimpleAction.entries.firstOrNull { it.id == type }
    }

    private fun JsonObject.text(name: String) = get(name)?.jsonPrimitive?.contentOrNull

    private fun JsonObject.key(name: String) = text(name)?.let(ComponentKey::fromString)

    private const val TYPE = "type"
    private const val APP = "openApp"
    private const val SHORTCUT = "openShortcut"
    private const val WEBSITE = "openWebsite"
    private const val FOLDER = "openFolder"
    private const val PANEL_FOLDER = "panelFolder"
    private const val WIDGET = "showWidget"
}
