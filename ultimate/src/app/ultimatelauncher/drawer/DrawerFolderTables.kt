package app.ultimatelauncher.drawer

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/*
 * How the folders of the app drawer are saved. The names of the tables and columns can't change
 * without a migration, or everybody would lose their folders. Some columns aren't used anymore.
 */

@Entity(tableName = "Folders")
data class FolderRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val hide: Boolean = false,
    val rank: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "FolderItems",
    foreignKeys = [
        ForeignKey(
            entity = FolderRow::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["folderId"])],
)
data class FolderAppRow(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val folderId: Int,
    val rank: Int = 0,
    @ColumnInfo(name = "item_info") val app: String?,
    val timestamp: Long = System.currentTimeMillis(),
)

data class FolderWithApps(
    @Embedded val folder: FolderRow,
    @Relation(parentColumn = "id", entityColumn = "folderId") val apps: List<FolderAppRow>,
)

@Dao
interface DrawerFolderDao {

    @Transaction
    @Query("SELECT * FROM Folders ORDER BY rank, id")
    fun observeAll(): Flow<List<FolderWithApps>>

    @Query("SELECT COALESCE(MAX(rank), -1) + 1 FROM Folders")
    suspend fun getNextRank(): Int

    @Insert
    suspend fun insert(folder: FolderRow): Long

    @Insert
    suspend fun insert(apps: List<FolderAppRow>)

    @Query("UPDATE Folders SET title = :title WHERE id = :id")
    suspend fun rename(id: Int, title: String)

    @Query("UPDATE Folders SET rank = :rank WHERE id = :id")
    suspend fun setRank(id: Int, rank: Int)

    @Query("DELETE FROM Folders WHERE id = :id")
    suspend fun delete(id: Int)

    @Query("DELETE FROM FolderItems WHERE folderId = :id")
    suspend fun clear(id: Int)

    @Transaction
    suspend fun create(title: String, apps: List<String>): Int {
        val id = insert(FolderRow(title = title, rank = getNextRank())).toInt()
        insert(toRows(id, apps))
        return id
    }

    @Transaction
    suspend fun setApps(folders: Map<Int, List<String>>) = folders.forEach { (id, apps) ->
        clear(id)
        insert(toRows(id, apps))
    }

    @Transaction
    suspend fun setOrder(ids: List<Int>) = ids.forEachIndexed { rank, id -> setRank(id, rank) }

    private fun toRows(folder: Int, apps: List<String>) = apps.distinct().mapIndexed { rank, app -> FolderAppRow(folderId = folder, rank = rank, app = app) }
}
