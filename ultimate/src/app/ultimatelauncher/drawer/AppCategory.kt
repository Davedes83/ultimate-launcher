package app.ultimatelauncher.drawer

import androidx.annotation.StringRes
import com.android.launcher3.R

/** What an app is for. The app drawer can show the apps like this, in this order. */
enum class AppCategory(@StringRes val title: Int) {
    SOCIAL(R.string.category_social),
    WORK(R.string.category_work),
    PHOTOS(R.string.category_photos),
    VIDEO(R.string.category_video),
    MUSIC(R.string.category_music),
    GAMES(R.string.category_games),
    MONEY(R.string.category_money),
    SHOPPING(R.string.category_shopping),
    TRAVEL(R.string.category_travel),
    HEALTH(R.string.category_health),
    READING(R.string.category_reading),
    LEARNING(R.string.category_learning),
    HOME(R.string.category_home),
    TOOLS(R.string.category_tools),
    OTHER(R.string.category_other),
    ;

    companion object {
        fun fromName(name: String) = entries.firstOrNull { it.name == name }
    }
}
