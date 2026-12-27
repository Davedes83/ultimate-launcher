package app.ultimatelauncher.themes

import app.ultimatelauncher.context
import app.ultimatelauncher.settings.UltimateSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Themes that the user has saved, or got from somebody else. */
class SavedThemesTest {
    private val themes = SavedThemes.get(context)
    private val settings = UltimateSettings.get(context)
    private val folder = File(context.filesDir, SavedThemes.FOLDER)

    @Before
    fun start() = runBlocking {
        folder.deleteRecursively()
        themes.load()
    }

    private fun zip(vararg files: Pair<String, ByteArray>) = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            files.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
            }
        }
    }.toByteArray()

    @Test
    fun aThemeSurvivesSharing() = runBlocking {
        val id = themes.saveNow("Mine \u2764")
        val theme = themes.themes.value!!.single { it.id == id }
        val file = ByteArrayOutputStream().also { themes.export(theme, it) }.toByteArray()
        themes.delete(theme)
        assertEquals(emptyList<Theme>(), themes.themes.value)
        val copy = themes.import(file.inputStream())
        assertEquals("Mine \u2764", copy.name)
        assertTrue(Look.isStill(settings, copy.look))
        assertEquals(listOf(copy.id), themes.themes.value!!.map { it.id })
    }

    @Test
    fun aBrokenThemeLeavesNothingBehind() {
        val broken = listOf(
            "nothing" to ByteArray(0),
            "text" to "Hello".toByteArray(),
            "no description" to zip("wallpaper" to byteArrayOf(1)),
            "a broken description" to zip("theme.json" to "{".toByteArray()),
            "no picture" to zip("theme.json" to "{}".toByteArray(), "wallpaper" to "Hello".toByteArray()),
        )
        for ((name, content) in broken) {
            assertThrows(name, IOException::class.java) { runBlocking { themes.import(content.inputStream()) } }
            assertEquals(name, emptyList<String>(), folder.list().orEmpty().toList())
        }
    }

    @Test
    fun aThemeOfAnotherVersionIsUsedAsFarAsPossible() = runBlocking {
        val theme = themes.import(zip("theme.json" to """{"name":"New\u0007 one","look":{"unknown":5,"themed_icons":"wrong"},"more":[1]}""".toByteArray(), "something/else" to byteArrayOf(1)).inputStream())
        assertEquals("New one", theme.name)
        assertNotNull(theme.look)
        assertEquals(1, folder.list().orEmpty().size)
    }

    @Test
    fun aRenamedThemeStaysTheSame() = runBlocking {
        themes.saveNow("Old name")
        val theme = themes.themes.value!!.single()
        themes.rename(theme, "New name")
        val renamed = themes.themes.value!!.single()
        assertEquals("New name", renamed.name)
        assertEquals(theme.id, renamed.id)
        assertEquals(theme.time, renamed.time)
        assertTrue(Look.isStill(settings, renamed.look))
    }
}
