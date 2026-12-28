package app.ultimatelauncher.fonts

import android.content.Context
import android.util.JsonReader
import androidx.annotation.WorkerThread

/** The list of the Google Fonts website. */
internal object GoogleFonts {
    /** The ones that many people like, so that one doesn't have to search in almost two thousand. */
    private val POPULAR = listOf(
        "Roboto", "Inter", "Poppins", "Montserrat", "Nunito", "Lato", "Open Sans", "Quicksand", "Comfortaa",
        "Outfit", "Figtree", "Space Grotesk", "Oswald", "Playfair Display", "Pacifico", "Ubuntu",
    )

    class Lists(val popular: List<GoogleFont>, val all: List<GoogleFont>)

    @WorkerThread
    fun load(context: Context): Lists {
        val all = context.assets.open("google_fonts.json").reader().use { read(JsonReader(it)) }.sortedBy { it.family }
        val byName = all.associateBy { it.family }
        return Lists(POPULAR.mapNotNull(byName::get), all)
    }

    private fun read(json: JsonReader) = buildList {
        json.beginObject()
        json.nextName()
        json.beginArray()
        while (json.hasNext()) add(readFont(json))
    }

    private fun readFont(json: JsonReader): GoogleFont {
        var family = ""
        val variants = mutableListOf<String>()
        json.beginObject()
        while (json.hasNext()) {
            when (json.nextName()) {
                "family" -> family = json.nextString()

                "variants" -> {
                    json.beginArray()
                    while (json.hasNext()) variants += json.nextString()
                    json.endArray()
                }

                else -> json.skipValue()
            }
        }
        json.endObject()
        return GoogleFont(family, variants.firstOrNull() ?: "regular", variants).with(LauncherFont.REGULAR, isItalic = false)
    }
}
