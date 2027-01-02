package app.ultimatelauncher.icons

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.android.launcher3.util.ComponentKey
import kotlinx.serialization.Serializable

/** An icon in an icon pack, of an app or in a picture. The names of the columns are in databases on phones and in backups. */
@Serializable
data class PackIcon(
    /** The package of the icon pack, or [APPS] or [PICTURES]. */
    @ColumnInfo(name = "packPackageName") val pack: String,
    @ColumnInfo(name = "drawableName") val name: String,
    val label: String = name,
    val type: Type = Type.Normal,
) {
    enum class Type {
        Normal,

        /** There's one icon for each day. Its number comes after the name. */
        Calendar,
    }

    companion object {
        /** The name is an app, whose own icon is used. */
        const val APPS = ""

        /** The name is a file that the user made from a picture. */
        const val PICTURES = "picture"
    }
}

/** The icon that the user chose for one app. */
@Entity(tableName = "IconOverride")
data class CustomIcon(
    @PrimaryKey @ColumnInfo(name = "target") val app: ComponentKey,
    @Embedded val icon: PackIcon,
)

@Dao
interface CustomIconDao {
    @Query("SELECT * FROM IconOverride")
    suspend fun getAll(): List<CustomIcon>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(icon: CustomIcon)

    @Query("DELETE FROM IconOverride WHERE target = :app")
    suspend fun remove(app: ComponentKey)

    @Query("DELETE FROM IconOverride")
    suspend fun removeAll()
}
