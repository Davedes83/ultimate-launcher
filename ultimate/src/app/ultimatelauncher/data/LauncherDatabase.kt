package app.ultimatelauncher.data

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import app.ultimatelauncher.drawer.DrawerFolderDao
import app.ultimatelauncher.drawer.FolderAppRow
import app.ultimatelauncher.drawer.FolderRow
import app.ultimatelauncher.icons.CustomIcon
import app.ultimatelauncher.icons.CustomIconDao
import com.android.launcher3.util.ComponentKey

/**
 * The chosen icons and the folders of the app drawer. It's a part of the backups, and people have backups of all versions.
 * So its tables can only change together with a new [VERSION] and a way to get there.
 */
@Database(entities = [CustomIcon::class, OldWallpaper::class, FolderRow::class, FolderAppRow::class], version = LauncherDatabase.VERSION)
@TypeConverters(ComponentKeys::class)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun customIconDao(): CustomIconDao
    abstract fun drawerFolderDao(): DrawerFolderDao

    companion object {
        const val VERSION = 3
        private const val FILE = "preferences"
        private const val ID = "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"
        private const val INDEX = "CREATE INDEX IF NOT EXISTS `index_FolderItems_folderId` ON `FolderItems` (`folderId`)"

        private val FROM_1 = Migration(1, 3) { database ->
            database.execSQL("CREATE TABLE IF NOT EXISTS `Wallpapers` ($ID, `imagePath` TEXT NOT NULL, `rank` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `checksum` TEXT)")
            database.execSQL("CREATE TABLE IF NOT EXISTS `Folders` ($ID, `title` TEXT NOT NULL, `hide` INTEGER NOT NULL, `rank` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL)")
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `FolderItems` ($ID, `folderId` INTEGER NOT NULL, `rank` INTEGER NOT NULL, `item_info` TEXT, `timestamp` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`folderId`) REFERENCES `Folders`(`id`) ON UPDATE CASCADE ON DELETE CASCADE)",
            )
            database.execSQL(INDEX)
        }
        private val FROM_2 = Migration(2, 3) { it.execSQL(INDEX) }

        private var opened: LauncherDatabase? = null

        /** Works on every thread. It mustn't wait for the main thread, which may be waiting for something that needs this. */
        fun get(context: Context): LauncherDatabase = synchronized(this) {
            opened ?: Room.databaseBuilder(context.applicationContext, LauncherDatabase::class.java, FILE).addMigrations(FROM_1, FROM_2).build().also { opened = it }
        }
    }
}

class ComponentKeys {
    @TypeConverter
    fun format(key: ComponentKey?) = key?.toString()

    @TypeConverter
    fun parse(text: String?) = text?.let(ComponentKey::fromString)
}

/** Isn't used any more, but old backups have the table. */
@Entity(tableName = "Wallpapers")
class OldWallpaper(@PrimaryKey(autoGenerate = true) val id: Long, val imagePath: String, val rank: Int, val timestamp: Long, val checksum: String?)
