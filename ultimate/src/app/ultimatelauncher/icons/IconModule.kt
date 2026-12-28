package app.ultimatelauncher.icons

import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.LauncherIconProvider
import dagger.Binds
import dagger.Module

/** Puts our icons in the place of Google's. */
@Module
abstract class IconModule {
    @Binds
    abstract fun bindThemeManager(manager: IconThemeManager): ThemeManager

    @Binds
    abstract fun bindIconProvider(provider: AppIconProvider): LauncherIconProvider
}
