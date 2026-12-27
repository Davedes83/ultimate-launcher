package app.ultimatelauncher.settings.pages

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** Shows a home screen as large as fits well above the switches. */
@Composable
internal fun BackupPicture(home: Bitmap?, needsDarkText: Boolean, isLoading: Boolean = false, wallpaper: @Composable BoxScope.() -> Unit) {
    val window = LocalWindowInfo.current.containerSize
    val ratio = if (home != null) home.width.toFloat() / home.height else minOf(window.width, window.height).toFloat() / maxOf(window.width, window.height, 1)
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Box(
            Modifier
                .height(360.dp)
                .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .clip(MaterialTheme.shapes.extraLarge)
                // The labels of the picture have to stay readable without a wallpaper
                .background(if (needsDarkText) Color.LightGray else Color.DarkGray),
            Alignment.Center,
        ) {
            wallpaper()
            if (home != null) Image(home.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (isLoading) CircularProgressIndicator()
        }
    }
}
