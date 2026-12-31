package app.ultimatelauncher.themes

import android.content.Intent
import android.net.Uri
import app.ultimatelauncher.context
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** For which files Android offers the launcher. */
class OpenThemeTest {

    private fun isOffered(intent: Intent) = context.packageManager.queryIntentActivities(intent.setPackage(context.packageName), 0)
        .any { it.activityInfo.name == OpenThemeActivity::class.java.name }

    private fun canOpen(type: String, path: String) = isOffered(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://org.example.files/$path"), type))

    private fun canGet(type: String) = isOffered(Intent(Intent.ACTION_SEND).setType(type))

    @Test
    fun themesAreFound() {
        assertTrue("without a name", canOpen(UNKNOWN, "document/123"))
        assertTrue("with a name", canOpen("application/zip", "Download/My%20theme.launchertheme"))
        assertTrue("with more dots", canOpen("text/plain", "org.example/My.theme%20(1).launchertheme"))
        assertTrue("shared", canGet(UNKNOWN))
    }

    @Test
    fun otherFilesAreLeftAlone() {
        assertFalse("a zip file", canOpen("application/zip", "Download/photos.zip"))
        assertFalse("a picture", canOpen("image/jpeg", "pictures/5"))
        assertFalse("a shared picture", canGet("image/jpeg"))
        assertFalse("a shared zip file", canGet("application/zip"))
    }
}

private const val UNKNOWN = "application/octet-stream"
