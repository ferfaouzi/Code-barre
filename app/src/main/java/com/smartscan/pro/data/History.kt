package com.smartscan.pro.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** kind: 0 = scanned, 1 = created */
@Entity(tableName = "history", indices = [Index("createdAt"), Index("favorite")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    /** CodeFormat name for created codes, scanner format label for scans (e.g. "QR_CODE"). */
    val format: String,
    val kind: Int,
    /** ParsedContent.typeKey (URL, WIFI, TEXT...) */
    val contentType: String,
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Optional title (e.g. QR type or user label). */
    val label: String = "",
) {
    val isScan get() = kind == KIND_SCAN

    companion object {
        const val KIND_SCAN = 0
        const val KIND_CREATED = 1
    }
}

enum class HistoryFilter { ALL, SCANS, CREATED, FAVORITES }

@Dao
interface HistoryDao {
    @Query(
        """
        SELECT * FROM history
        WHERE (:query = '' OR content LIKE '%' || :query || '%' OR label LIKE '%' || :query || '%' OR format LIKE '%' || :query || '%')
          AND (:kind < 0 OR kind = :kind)
          AND (:favoritesOnly = 0 OR favorite = 1)
        ORDER BY createdAt DESC
        """
    )
    fun observe(query: String, kind: Int, favoritesOnly: Boolean): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY createdAt DESC")
    suspend fun all(): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE id IN (:ids) ORDER BY createdAt DESC")
    suspend fun byIds(ids: List<Long>): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE id = :id")
    fun observeById(id: Long): Flow<HistoryEntity?>

    @Query("SELECT * FROM history WHERE content = :content AND format = :format AND kind = :kind ORDER BY createdAt DESC LIMIT 1")
    suspend fun findSame(content: String, format: String, kind: Int): HistoryEntity?

    @Insert
    suspend fun insert(item: HistoryEntity): Long

    @Query("UPDATE history SET createdAt = :time WHERE id = :id")
    suspend fun touch(id: Long, time: Long)

    @Query("UPDATE history SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM history WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("DELETE FROM history")
    suspend fun deleteAll()
}

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun history(): HistoryDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "smartscan.db")
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}

class HistoryRepository(private val dao: HistoryDao) {

    fun observe(query: String, filter: HistoryFilter): Flow<List<HistoryEntity>> = dao.observe(
        query.trim(),
        when (filter) {
            HistoryFilter.SCANS -> HistoryEntity.KIND_SCAN
            HistoryFilter.CREATED -> HistoryEntity.KIND_CREATED
            else -> -1
        },
        filter == HistoryFilter.FAVORITES,
    )

    fun observeById(id: Long) = dao.observeById(id)

    suspend fun all() = dao.all()
    suspend fun byIds(ids: Collection<Long>) = dao.byIds(ids.toList())

    /**
     * Adds an entry. A created code identical to an existing one only refreshes its date
     * (so exporting the same code several times does not flood the history).
     */
    suspend fun add(content: String, format: String, kind: Int, contentType: String, label: String = ""): Long {
        if (kind == HistoryEntity.KIND_CREATED) {
            val same = dao.findSame(content, format, kind)
            if (same != null) {
                dao.touch(same.id, System.currentTimeMillis())
                return same.id
            }
        }
        return dao.insert(HistoryEntity(content = content, format = format, kind = kind, contentType = contentType, label = label))
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)
    suspend fun delete(ids: Collection<Long>) = dao.delete(ids.toList())
    suspend fun deleteAll() = dao.deleteAll()
}
